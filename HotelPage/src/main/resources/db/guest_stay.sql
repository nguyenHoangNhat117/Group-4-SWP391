-- Sau extension_finance_review.sql và online_arrival_party.sql. Dừng ứng dụng trước khi chạy.
SET XACT_ABORT ON;
BEGIN TRAN;
IF COL_LENGTH('dbo.StayCharge','ExtensionRequestAmount') IS NULL OR COL_LENGTH('dbo.BookingDetail','ActualAdults') IS NULL
 OR COL_LENGTH('dbo.BookingDetail','BookedInfants') IS NULL
 THROW 51000,N'Cần cài online_room_party_pricing.sql, online_arrival_party.sql và extension_finance_review.sql trước.',1;
IF COL_LENGTH('dbo.RoomType','IncludedAdults') IS NULL
 ALTER TABLE dbo.RoomType ADD IncludedAdults int NULL;
IF COL_LENGTH('dbo.BookingDetail','BookedIncludedAdults') IS NULL
 ALTER TABLE dbo.BookingDetail ADD BookedIncludedAdults int NULL, AdultFee decimal(18,2) NULL, AllocatedFee decimal(18,2) NULL;
IF COL_LENGTH('dbo.BookingDetail','AllocatedIncluded') IS NULL
 ALTER TABLE dbo.BookingDetail ADD AllocatedIncluded int NULL;
IF COL_LENGTH('dbo.StayCharge','GuestFrom') IS NULL
 ALTER TABLE dbo.StayCharge ADD GuestFrom date NULL,GuestTo date NULL,GuestExtensionID int NULL,
 GuestIncluded int NULL,GuestAdults int NULL,GuestChildren int NULL,GuestInfants int NULL,GuestBase decimal(18,2) NULL,
 GuestReversed decimal(18,2) NULL;
-- Only a refund may cover reversed guest fees. Reductions remain capped at the room charge.
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_ExtensionRequest;
EXEC(N'ALTER TABLE dbo.StayCharge ADD CONSTRAINT CK_StayCharge_ExtensionRequest CHECK (
        (ExtensionRequestType IS NULL AND ExtensionRequestAmount IS NULL AND (CancelState IS NULL OR CancelState<>''pending''))
        OR (Kind=''extension'' AND CancelState IS NOT NULL AND ExtensionRequestType IS NOT NULL
          AND ExtensionRequestType IN (''refund'',''reduction'') AND ExtensionRequestAmount IS NOT NULL
          AND ExtensionRequestAmount>0 AND ExtensionRequestAmount<=Amount + CASE WHEN ExtensionRequestType=''refund'' THEN COALESCE(GuestReversed,0) ELSE 0 END))');
IF OBJECT_ID('dbo.CK_GuestFeeRange','C') IS NULL
 EXEC(N'ALTER TABLE dbo.StayCharge WITH CHECK ADD CONSTRAINT CK_GuestFeeRange CHECK (
    (GuestReversed IS NULL OR (Kind=''extension'' AND GuestReversed>=0))
    AND (Kind<>''extra_guest'' OR (BookingDetailID IS NOT NULL AND GuestFrom IS NOT NULL AND GuestTo IS NOT NULL
      AND GuestFrom<GuestTo AND Quantity=DATEDIFF(day,GuestFrom,GuestTo) AND Amount=Quantity*UnitPrice)))');
IF OBJECT_ID('dbo.GuestStayChange','U') IS NULL
 CREATE TABLE dbo.GuestStayChange(
 ChangeID int IDENTITY PRIMARY KEY, BookingDetailID int NOT NULL REFERENCES dbo.BookingDetail(BookingDetailID),
 EffectiveFrom date NOT NULL, ExpectedDeparture date NOT NULL, ShortStay bit NOT NULL, Adults int NOT NULL, Children int NOT NULL, Infants int NOT NULL,
 RecordedBy int NOT NULL, RecordedAt datetime2 NOT NULL DEFAULT SYSUTCDATETIME(), Reason nvarchar(180) NOT NULL);
IF NOT EXISTS (SELECT 1 FROM sys.indexes WHERE object_id=OBJECT_ID('dbo.GuestStayChange') AND name='IX_GuestChange')
 CREATE INDEX IX_GuestChange ON dbo.GuestStayChange(BookingDetailID,ChangeID);
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_Kind;
ALTER TABLE dbo.StayCharge WITH CHECK ADD CONSTRAINT CK_StayCharge_Kind
 CHECK (Kind IN ('service','rental','damage','adjustment','extension','extra_guest'));
EXEC(N'UPDATE dbo.RoomType SET IncludedAdults=Capacity WHERE IncludedAdults IS NULL;
UPDATE d SET BookedIncludedAdults=t.Capacity FROM dbo.BookingDetail d JOIN dbo.RoomType t ON t.RoomTypeID=d.RoomTypeID
WHERE d.BookedIncludedAdults IS NULL AND d.BookedAdults IS NOT NULL;');
COMMIT;
