-- Chạy trên database ứng dụng đã cài equipment_rental.sql, stay_charges.sql và room_stays.sql.
-- Dừng ứng dụng trong khi nâng cấp. Script có thể chạy lại và giữ nguyên dữ liệu đang có.
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.Equipment', N'U') IS NULL OR OBJECT_ID(N'dbo.StayCharge', N'U') IS NULL
    OR COL_LENGTH(N'dbo.BookingDetail', N'StayStartedAt') IS NULL
    THROW 51010, N'Cần cập nhật equipment_rental.sql, stay_charges.sql và room_stays.sql trước.', 1;

IF COL_LENGTH(N'dbo.Equipment', N'MaxCompensation') IS NULL
    ALTER TABLE dbo.Equipment ADD MaxCompensation decimal(12,0) NULL
        CONSTRAINT CK_Equipment_MaxCompensation CHECK (MaxCompensation BETWEEN 0 AND 1000000000);

IF OBJECT_ID(N'dbo.RoomTypeEquipment', N'U') IS NULL
    CREATE TABLE dbo.RoomTypeEquipment (
        RoomTypeID int NOT NULL REFERENCES dbo.RoomType(RoomTypeID) ON DELETE CASCADE,
        EquipmentID int NOT NULL REFERENCES dbo.Equipment(EquipmentID),
        Quantity int NOT NULL CHECK (Quantity BETWEEN 1 AND 1000),
        CONSTRAINT PK_RoomTypeEquipment PRIMARY KEY (RoomTypeID, EquipmentID)
    );

IF OBJECT_ID(N'dbo.RoomEquipmentInspection', N'U') IS NULL
    CREATE TABLE dbo.RoomEquipmentInspection (
        BookingDetailID int NOT NULL PRIMARY KEY REFERENCES dbo.BookingDetail(BookingDetailID),
        CapturedAt datetime2(7) NOT NULL DEFAULT SYSUTCDATETIME(),
        CheckedAt datetime2(7) NULL,
        CheckedBy int NULL REFERENCES dbo.[User](UserID),
        CONSTRAINT CK_RoomEquipmentInspection_Checked CHECK (
            (CheckedAt IS NULL AND CheckedBy IS NULL) OR (CheckedAt IS NOT NULL AND CheckedBy IS NOT NULL))
    );

IF OBJECT_ID(N'dbo.RoomEquipmentInspectionItem', N'U') IS NULL
BEGIN
    CREATE TABLE dbo.RoomEquipmentInspectionItem (
        BookingDetailID int NOT NULL REFERENCES dbo.RoomEquipmentInspection(BookingDetailID),
        EquipmentID int NOT NULL REFERENCES dbo.Equipment(EquipmentID),
        EquipmentName nvarchar(150) NOT NULL,
        Quantity int NOT NULL CHECK (Quantity BETWEEN 1 AND 1000),
        AffectedQuantity int NULL,
        Condition varchar(12) NULL,
        Note nvarchar(250) NULL,
        ProposedUnitPrice decimal(12,0) NULL,
        MaxCompensation decimal(12,0) NULL,
        ChargeID int NULL REFERENCES dbo.StayCharge(ChargeID),
        CONSTRAINT PK_RoomEquipmentInspectionItem PRIMARY KEY (BookingDetailID, EquipmentID),
        CONSTRAINT CK_RoomEquipmentInspectionItem_Result CHECK (
            (AffectedQuantity IS NULL AND Condition IS NULL AND ProposedUnitPrice IS NULL
                AND MaxCompensation IS NULL AND ChargeID IS NULL)
            OR (Condition IS NOT NULL AND AffectedQuantity IS NOT NULL AND MaxCompensation IS NOT NULL
                AND ProposedUnitPrice IS NOT NULL AND ProposedUnitPrice BETWEEN 0 AND MaxCompensation
                AND ((Condition IN ('ok', 'wear') AND AffectedQuantity = 0 AND ProposedUnitPrice = 0 AND ChargeID IS NULL)
                  OR (Condition IN ('partial', 'lost') AND AffectedQuantity BETWEEN 1 AND Quantity AND ChargeID IS NOT NULL)))
        )
    );
    CREATE UNIQUE INDEX UX_RoomEquipmentInspectionItem_Charge
        ON dbo.RoomEquipmentInspectionItem(ChargeID) WHERE ChargeID IS NOT NULL;
END;

COMMIT;
