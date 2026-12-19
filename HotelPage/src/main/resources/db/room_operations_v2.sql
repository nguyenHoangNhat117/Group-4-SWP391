-- Upgrade the existing HotelDB_17.12 database. Run in the application database.
-- Existing invoices and completed inspections are retained.
SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET QUOTED_IDENTIFIER ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.RoomSupply','AdultQty') IS NULL
BEGIN
    ALTER TABLE dbo.RoomSupply ADD AdultQty int NOT NULL CONSTRAINT DF_RoomSupply_AdultQty DEFAULT 0,
        ChildQty int NOT NULL CONSTRAINT DF_RoomSupply_ChildQty DEFAULT 0,
        InfantQty int NOT NULL CONSTRAINT DF_RoomSupply_InfantQty DEFAULT 0,
        RoomQty int NOT NULL CONSTRAINT DF_RoomSupply_RoomQty DEFAULT 0,
        BedQty int NOT NULL CONSTRAINT DF_RoomSupply_BedQty DEFAULT 0;
END;
IF COL_LENGTH('dbo.Equipment','PartialCompensation') IS NULL
    ALTER TABLE dbo.Equipment ADD PartialCompensation decimal(18,2) NULL;
GO
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name='CK_RoomSupply_Allocation')
BEGIN
    -- Seed suggestions from the current catalog. Admin may edit these independently.
    UPDATE dbo.RoomSupply SET
        AdultQty=CASE WHEN CatalogImageKey='water' THEN 2 WHEN CatalogImageKey IN ('blanket','bolster','sheet','mirror') THEN 0 ELSE 1 END,
        ChildQty=CASE WHEN CatalogImageKey IN ('water','bath-towel','face-towel','dental','slippers','pillow') THEN 1 ELSE 0 END,
        InfantQty=CASE WHEN CatalogImageKey IN ('bath-towel','face-towel','pillow') THEN 1 ELSE 0 END,
        RoomQty=CASE WHEN CatalogImageKey='mirror' THEN 1 ELSE 0 END,
        BedQty=CASE WHEN CatalogImageKey IN ('blanket','bolster','sheet') THEN 1 ELSE 0 END;
    ALTER TABLE dbo.RoomSupply ADD CONSTRAINT CK_RoomSupply_Allocation CHECK (
        AdultQty BETWEEN 0 AND 1000 AND ChildQty BETWEEN 0 AND 1000 AND InfantQty BETWEEN 0 AND 1000
        AND RoomQty BETWEEN 0 AND 1000 AND BedQty BETWEEN 0 AND 1000);
END;
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name='CK_Equipment_PartialCompensation')
BEGIN
    UPDATE dbo.Equipment SET PartialCompensation=ROUND(MaxCompensation/2,0) WHERE MaxCompensation IS NOT NULL;
    ALTER TABLE dbo.Equipment ADD CONSTRAINT CK_Equipment_PartialCompensation CHECK (
        PartialCompensation IS NULL OR (PartialCompensation>=0 AND PartialCompensation<=MaxCompensation));
END;
IF OBJECT_ID('dbo.RoomCleaningSchedule','U') IS NULL
BEGIN
    CREATE TABLE dbo.RoomCleaningSchedule (
        FloorNumber tinyint NOT NULL PRIMARY KEY REFERENCES dbo.RoomFloor(FloorNumber),
        StartTime time(0) NOT NULL,
        EndTime time(0) NOT NULL,
        EffectiveFrom date NOT NULL,
        CONSTRAINT CK_RoomCleaningSchedule_Time CHECK (EndTime>StartTime)
    );
    INSERT dbo.RoomCleaningSchedule(FloorNumber,StartTime,EndTime,EffectiveFrom)
    SELECT FloorNumber,CASE WHEN FloorNumber<=3 THEN '11:00' ELSE '11:30' END,
        CASE WHEN FloorNumber<=3 THEN '11:30' ELSE '12:00' END,
        CONVERT(date,DATEADD(hour,7,SYSUTCDATETIME())) FROM dbo.RoomFloor;
END;
IF OBJECT_ID('dbo.RoomStaySupply','U') IS NULL
BEGIN
    CREATE TABLE dbo.RoomStaySupply (
        BookingDetailID int NOT NULL REFERENCES dbo.BookingDetail(BookingDetailID),
        SupplyID int NOT NULL REFERENCES dbo.RoomSupply(SupplyID),
        ItemName nvarchar(250) NOT NULL, UnitPrice decimal(18,2) NOT NULL,
        AdultQty int NOT NULL, ChildQty int NOT NULL, InfantQty int NOT NULL, RoomQty int NOT NULL, BedQty int NOT NULL,
        TargetQty int NOT NULL, ExpectedQty int NOT NULL, IssuedToday int NOT NULL, IssueDate date NOT NULL,
        Revision rowversion NOT NULL,
        PRIMARY KEY(BookingDetailID,SupplyID),
        CONSTRAINT CK_RoomStaySupply_Counts CHECK(TargetQty>=0 AND ExpectedQty>=0 AND IssuedToday>=0 AND UnitPrice>=0)
    );
    CREATE TABLE dbo.RoomStayEquipment (
        BookingDetailID int NOT NULL REFERENCES dbo.BookingDetail(BookingDetailID),
        EquipmentID int NOT NULL REFERENCES dbo.Equipment(EquipmentID),
        EquipmentName nvarchar(250) NOT NULL, Quantity int NOT NULL, HealthyQty int NOT NULL,
        PartialPrice decimal(18,2) NOT NULL, FullPrice decimal(18,2) NOT NULL,
        Revision rowversion NOT NULL,
        PRIMARY KEY(BookingDetailID,EquipmentID),
        CONSTRAINT CK_RoomStayEquipment_Counts CHECK(Quantity>0 AND HealthyQty BETWEEN 0 AND Quantity AND PartialPrice BETWEEN 0 AND FullPrice)
    );
    CREATE TABLE dbo.RoomOperationTask (
        TaskID int IDENTITY PRIMARY KEY,
        BookingDetailID int NOT NULL REFERENCES dbo.BookingDetail(BookingDetailID),
        RoomNumber int NOT NULL,
        Kind varchar(20) NOT NULL,
        WorkDate date NOT NULL,
        ScheduledStart datetime2(0) NOT NULL, ScheduledEnd datetime2(0) NOT NULL,
        CreatedBy int NULL REFERENCES dbo.[User](UserID),
        CheckedBy int NULL REFERENCES dbo.[User](UserID),
        CheckedAt datetime2 NULL,
        CancelledAt datetime2 NULL, CancelledBy int NULL REFERENCES dbo.[User](UserID),
        ScheduleNote nvarchar(500) NULL, Note nvarchar(500) NULL,
        AdultsAtReport int NULL, ChildrenAtReport int NULL, InfantsAtReport int NULL, GuestsAtReport int NULL,
        Revision rowversion NOT NULL,
        CONSTRAINT CK_RoomOperationTask_Kind CHECK(Kind IN ('arrival','daily','extra','adjust','checkout','post_checkout','maintenance')),
        CONSTRAINT CK_RoomOperationTask_Time CHECK(ScheduledEnd>=ScheduledStart),
        CONSTRAINT CK_RoomOperationTask_Checked CHECK((CheckedAt IS NULL AND CheckedBy IS NULL) OR (CheckedAt IS NOT NULL AND CheckedBy IS NOT NULL))
    );
    CREATE UNIQUE INDEX UX_RoomOperationTask_Daily ON dbo.RoomOperationTask(BookingDetailID,WorkDate) WHERE Kind='daily';
    CREATE UNIQUE INDEX UX_RoomOperationTask_Arrival ON dbo.RoomOperationTask(BookingDetailID) WHERE Kind='arrival';
    CREATE UNIQUE INDEX UX_RoomOperationTask_Checkout ON dbo.RoomOperationTask(BookingDetailID) WHERE Kind='checkout';
    CREATE UNIQUE INDEX UX_RoomOperationTask_PostCheckout ON dbo.RoomOperationTask(BookingDetailID) WHERE Kind='post_checkout';
    CREATE UNIQUE INDEX UX_RoomOperationTask_Extra ON dbo.RoomOperationTask(BookingDetailID,ScheduledStart,ScheduledEnd) WHERE Kind='extra';
    CREATE INDEX IX_RoomOperationTask_Date ON dbo.RoomOperationTask(WorkDate,Kind);
    CREATE TABLE dbo.RoomOperationSupplyLine (
        TaskID int NOT NULL REFERENCES dbo.RoomOperationTask(TaskID),
        SupplyID int NOT NULL REFERENCES dbo.RoomSupply(SupplyID),
        ItemName nvarchar(250) NOT NULL, UnitPrice decimal(18,2) NOT NULL,
        TargetQty int NOT NULL, BeforeQty int NOT NULL, CountedQty int NOT NULL, AddedQty int NOT NULL, ReturnedQty int NOT NULL, AfterQty int NOT NULL,
        ChargeID int NULL REFERENCES dbo.StayCharge(ChargeID),
        PRIMARY KEY(TaskID,SupplyID),
        CONSTRAINT CK_RoomOperationSupplyLine_Counts CHECK(TargetQty>=0 AND BeforeQty>=0 AND CountedQty BETWEEN 0 AND BeforeQty
            AND AddedQty>=0 AND ReturnedQty BETWEEN 0 AND CountedQty AND AfterQty=CountedQty+AddedQty-ReturnedQty)
    );
    CREATE TABLE dbo.RoomOperationEquipmentLine (
        TaskID int NOT NULL REFERENCES dbo.RoomOperationTask(TaskID),
        EquipmentID int NOT NULL REFERENCES dbo.Equipment(EquipmentID),
        EquipmentName nvarchar(250) NOT NULL, BeforeQty int NOT NULL, AffectedQty int NOT NULL,
        Condition varchar(12) NOT NULL, UnitPrice decimal(18,2) NOT NULL, Note nvarchar(250) NULL,
        ChargeID int NULL REFERENCES dbo.StayCharge(ChargeID),
        EscalatedQty int NOT NULL CONSTRAINT DF_RoomOperationEquipmentLine_Escalated DEFAULT 0,
        ResolvedBy int NULL REFERENCES dbo.[User](UserID), ResolvedAt datetime2 NULL, ResolutionNote nvarchar(250) NULL,
        CONSTRAINT PK_RoomOperationEquipmentLine PRIMARY KEY(TaskID,EquipmentID,Condition),
        CONSTRAINT CK_RoomOperationEquipmentLine_Condition CHECK(Condition IN ('ok','partial','lost') AND
            (Condition='ok' AND AffectedQty=0 OR Condition<>'ok' AND AffectedQty BETWEEN 1 AND BeforeQty)),
        CONSTRAINT CK_RoomOperationEquipmentLine_Escalated CHECK(EscalatedQty BETWEEN 0 AND AffectedQty),
        CONSTRAINT CK_RoomOperationEquipmentLine_Resolved CHECK((ResolvedAt IS NULL AND ResolvedBy IS NULL) OR (ResolvedAt IS NOT NULL AND ResolvedBy IS NOT NULL))
    );
    -- Existing occupied rooms keep the quantities and prices already captured at check-in.
    INSERT dbo.RoomStaySupply(BookingDetailID,SupplyID,ItemName,UnitPrice,AdultQty,ChildQty,InfantQty,RoomQty,BedQty,TargetQty,ExpectedQty,IssuedToday,IssueDate)
    SELECT s.BookingDetailID,s.SupplyID,s.ItemName,s.UnitPrice,c.AdultQty,c.ChildQty,c.InfantQty,c.RoomQty,c.BedQty,
        s.Quantity,COALESCE(s.RemainingQty,s.Quantity),s.Quantity,CONVERT(date,DATEADD(hour,7,SYSUTCDATETIME()))
    FROM dbo.RoomSupplyInspectionItem s JOIN dbo.RoomSupply c ON c.SupplyID=s.SupplyID
    JOIN dbo.BookingDetail d ON d.BookingDetailID=s.BookingDetailID JOIN dbo.Booking b ON b.BookingID=d.BookingID
    WHERE b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL;
    INSERT dbo.RoomStayEquipment(BookingDetailID,EquipmentID,EquipmentName,Quantity,HealthyQty,PartialPrice,FullPrice)
    SELECT s.BookingDetailID,s.EquipmentID,s.EquipmentName,s.Quantity,s.Quantity,
        COALESCE(e.PartialCompensation,0),COALESCE(s.MaxCompensation,e.MaxCompensation,0)
    FROM dbo.RoomEquipmentInspectionItem s JOIN dbo.Equipment e ON e.EquipmentID=s.EquipmentID
    JOIN dbo.BookingDetail d ON d.BookingDetailID=s.BookingDetailID JOIN dbo.Booking b ON b.BookingID=d.BookingID
    WHERE b.Status='checked_in' AND d.StayStartedAt IS NOT NULL AND d.StayEndedAt IS NULL
      AND s.Condition IS NULL;
END;
IF EXISTS (
    SELECT 1 FROM sys.key_constraints k
    WHERE k.parent_object_id=OBJECT_ID('dbo.RoomOperationEquipmentLine') AND k.type='PK'
      AND (SELECT COUNT(*) FROM sys.index_columns ic WHERE ic.object_id=k.parent_object_id AND ic.index_id=k.unique_index_id AND ic.key_ordinal>0)=2
)
BEGIN
    DECLARE @oldEquipmentPK sysname;
    SELECT @oldEquipmentPK=name FROM sys.key_constraints WHERE parent_object_id=OBJECT_ID('dbo.RoomOperationEquipmentLine') AND type='PK';
    DECLARE @dropEquipmentPK nvarchar(max)=N'ALTER TABLE dbo.RoomOperationEquipmentLine DROP CONSTRAINT '+QUOTENAME(@oldEquipmentPK);
    EXEC sp_executesql @dropEquipmentPK;
    ALTER TABLE dbo.RoomOperationEquipmentLine ADD CONSTRAINT PK_RoomOperationEquipmentLine PRIMARY KEY(TaskID,EquipmentID,Condition);
END;
IF COL_LENGTH('dbo.RoomOperationEquipmentLine','EscalatedQty') IS NULL
    ALTER TABLE dbo.RoomOperationEquipmentLine ADD EscalatedQty int NOT NULL CONSTRAINT DF_RoomOperationEquipmentLine_Escalated DEFAULT 0;
IF NOT EXISTS (SELECT 1 FROM sys.check_constraints WHERE name='CK_RoomOperationEquipmentLine_Escalated')
    EXEC(N'ALTER TABLE dbo.RoomOperationEquipmentLine ADD CONSTRAINT CK_RoomOperationEquipmentLine_Escalated CHECK(EscalatedQty BETWEEN 0 AND AffectedQty)');
IF COL_LENGTH('dbo.RoomStaySupply','Revision') IS NULL
    ALTER TABLE dbo.RoomStaySupply ADD Revision rowversion NOT NULL;
IF COL_LENGTH('dbo.RoomStayEquipment','Revision') IS NULL
    ALTER TABLE dbo.RoomStayEquipment ADD Revision rowversion NOT NULL;
IF EXISTS (SELECT 1 FROM sys.check_constraints WHERE name='CK_RoomOperationTask_Kind' AND definition NOT LIKE '%maintenance%')
BEGIN
    ALTER TABLE dbo.RoomOperationTask DROP CONSTRAINT CK_RoomOperationTask_Kind;
    ALTER TABLE dbo.RoomOperationTask ADD CONSTRAINT CK_RoomOperationTask_Kind CHECK(Kind IN ('arrival','daily','extra','adjust','checkout','post_checkout','maintenance'));
END;
IF COL_LENGTH('dbo.RoomOperationTask','AdultsAtReport') IS NULL
    ALTER TABLE dbo.RoomOperationTask ADD AdultsAtReport int NULL,ChildrenAtReport int NULL,InfantsAtReport int NULL,GuestsAtReport int NULL;
IF COL_LENGTH('dbo.RoomOperationTask','ScheduleNote') IS NULL
    ALTER TABLE dbo.RoomOperationTask ADD ScheduleNote nvarchar(500) NULL,CancelledBy int NULL REFERENCES dbo.[User](UserID);
IF OBJECT_ID('dbo.RoomOperationRecovery','U') IS NULL
    CREATE TABLE dbo.RoomOperationRecovery (
        RecoveryID int IDENTITY PRIMARY KEY, TaskID int NOT NULL, SupplyID int NOT NULL,
        Quantity int NOT NULL CHECK(Quantity>0), Note nvarchar(250) NOT NULL,
        ActorID int NOT NULL REFERENCES dbo.[User](UserID), RecoveredAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
        RequestKey uniqueidentifier NOT NULL UNIQUE,
        FOREIGN KEY(TaskID,SupplyID) REFERENCES dbo.RoomOperationSupplyLine(TaskID,SupplyID)
    );
-- Preserve physical issues from the last legacy inspection of a still occupied or dirty room.
-- Do not create compensation again or change the financial status of a historical charge.
INSERT dbo.RoomOperationTask(BookingDetailID,RoomNumber,Kind,WorkDate,ScheduledStart,ScheduledEnd,CheckedBy,CheckedAt,
    AdultsAtReport,ChildrenAtReport,InfantsAtReport,GuestsAtReport,Note)
SELECT d.BookingDetailID,d.RoomNumber,'checkout',CONVERT(date,DATEADD(hour,7,i.CheckedAt)),
    DATEADD(hour,7,i.CheckedAt),DATEADD(hour,7,i.CheckedAt),i.CheckedBy,i.CheckedAt,
    d.ActualAdults,d.ActualChildren,d.ActualInfants,d.ActualGuestCount,N'Báo cáo bàn giao từ phiên bản trước'
FROM dbo.RoomEquipmentInspection i JOIN dbo.BookingDetail d ON d.BookingDetailID=i.BookingDetailID
JOIN dbo.Booking b ON b.BookingID=d.BookingID JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber
WHERE i.CheckedAt IS NOT NULL
    AND (b.Status='checked_in' AND d.StayEndedAt IS NULL OR r.NeedsCleaning=1 AND d.StayEndedAt IS NOT NULL)
    AND NOT EXISTS (SELECT 1 FROM dbo.BookingDetail n WHERE n.RoomNumber=d.RoomNumber AND n.StayStartedAt>d.StayStartedAt)
    AND NOT EXISTS (SELECT 1 FROM dbo.RoomOperationTask t WHERE t.BookingDetailID=d.BookingDetailID AND t.Kind='checkout');
INSERT dbo.RoomStayEquipment(BookingDetailID,EquipmentID,EquipmentName,Quantity,HealthyQty,PartialPrice,FullPrice)
SELECT s.BookingDetailID,s.EquipmentID,s.EquipmentName,s.Quantity,s.Quantity-COALESCE(s.AffectedQuantity,0),
    COALESCE(e.PartialCompensation,0),COALESCE(e.MaxCompensation,s.MaxCompensation,0)
FROM dbo.RoomEquipmentInspectionItem s JOIN dbo.Equipment e ON e.EquipmentID=s.EquipmentID
JOIN dbo.RoomOperationTask t ON t.BookingDetailID=s.BookingDetailID AND t.Kind='checkout' AND t.Note=N'Báo cáo bàn giao từ phiên bản trước'
WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomStayEquipment old WHERE old.BookingDetailID=s.BookingDetailID AND old.EquipmentID=s.EquipmentID);
INSERT dbo.RoomOperationEquipmentLine(TaskID,EquipmentID,EquipmentName,BeforeQty,AffectedQty,Condition,UnitPrice,Note,ChargeID)
SELECT t.TaskID,s.EquipmentID,s.EquipmentName,s.Quantity,COALESCE(s.AffectedQuantity,0),
    CASE WHEN s.Condition IN ('partial','lost') THEN s.Condition ELSE 'ok' END,COALESCE(s.ProposedUnitPrice,0),s.Note,s.ChargeID
FROM dbo.RoomEquipmentInspectionItem s JOIN dbo.RoomOperationTask t ON t.BookingDetailID=s.BookingDetailID AND t.Kind='checkout'
    AND t.Note=N'Báo cáo bàn giao từ phiên bản trước'
WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomOperationEquipmentLine old WHERE old.TaskID=t.TaskID AND old.EquipmentID=s.EquipmentID);
INSERT dbo.RoomOperationSupplyLine(TaskID,SupplyID,ItemName,UnitPrice,TargetQty,BeforeQty,CountedQty,AddedQty,ReturnedQty,AfterQty,ChargeID)
SELECT t.TaskID,s.SupplyID,s.ItemName,s.UnitPrice,s.Quantity,s.Quantity,s.RemainingQty,0,0,s.RemainingQty,s.ChargeID
FROM dbo.RoomSupplyInspectionItem s JOIN dbo.RoomOperationTask t ON t.BookingDetailID=s.BookingDetailID AND t.Kind='checkout'
    AND t.Note=N'Báo cáo bàn giao từ phiên bản trước'
WHERE s.RemainingQty IS NOT NULL AND NOT EXISTS (SELECT 1 FROM dbo.RoomOperationSupplyLine old WHERE old.TaskID=t.TaskID AND old.SupplyID=s.SupplyID);
COMMIT TRANSACTION;
GO
SELECT 'room operations v2' AS Migration, COUNT(*) AS ConfiguredFloors FROM dbo.RoomCleaningSchedule;
