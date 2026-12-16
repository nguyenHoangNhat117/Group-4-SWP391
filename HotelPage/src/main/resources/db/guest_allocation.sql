SET XACT_ABORT ON;
BEGIN TRAN;
IF COL_LENGTH('dbo.BookingDetail','AllocatedFee') IS NULL
 THROW 51000,N'Cần chạy guest_stay.sql trước.',1;
IF COL_LENGTH('dbo.BookingDetail','AllocatedIncluded') IS NULL
 ALTER TABLE dbo.BookingDetail ADD AllocatedIncluded int NULL;
COMMIT;
