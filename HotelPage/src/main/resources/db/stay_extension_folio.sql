-- Apply after room_stays.sql with the application stopped. Review every legacy hold first.
SET XACT_ABORT ON;
BEGIN TRAN;
SELECT BookingID,StayExtensionKey,StayExtensionAmount,StayExtensionExpiresAt,ExtensionReview,
 CASE WHEN ExtensionReview=1 THEN 'review' WHEN StayExtensionExpiresAt>SYSUTCDATETIME() THEN 'active' ELSE 'expired' END AS HoldState
FROM dbo.Booking WITH (TABLOCKX,HOLDLOCK)
WHERE StayExtensionKey IS NOT NULL OR StayExtensionExpiresAt IS NOT NULL OR ExtensionReview=1;
IF @@ROWCOUNT>0 THROW 51000,N'Xác minh tiền và xử lý từng lượt giữ cũ trước khi nâng cấp.',1;
IF COL_LENGTH('dbo.BookingDetail','OriginalCheckOutDate') IS NULL
 ALTER TABLE dbo.BookingDetail ADD OriginalCheckOutDate date NULL;
IF COL_LENGTH('dbo.BookingDepartureFollowUp','ResolvedByExtension') IS NULL
 ALTER TABLE dbo.BookingDepartureFollowUp ADD ResolvedByExtension bit NOT NULL DEFAULT 0;
IF COL_LENGTH('dbo.StayCharge','ExtensionFrom') IS NULL
 ALTER TABLE dbo.StayCharge ADD ExtensionFrom date NULL, ExtensionTo date NULL,
 ExtensionGroupID uniqueidentifier NULL, ExtensionChildSurcharge decimal(18,2) NULL;
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_Kind;
ALTER TABLE dbo.StayCharge WITH CHECK ADD CONSTRAINT CK_StayCharge_Kind
 CHECK (Kind IN ('service','rental','damage','adjustment','extension'));
-- Baseline captured on first extension. Existing totals and payments remain intact.
COMMIT;
