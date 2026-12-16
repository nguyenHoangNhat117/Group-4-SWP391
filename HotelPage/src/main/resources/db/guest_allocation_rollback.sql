SET XACT_ABORT ON;
BEGIN TRAN;
IF COL_LENGTH('dbo.BookingDetail','AllocatedIncluded') IS NOT NULL
 EXEC(N'IF EXISTS(SELECT 1 FROM dbo.BookingDetail WITH(TABLOCKX,HOLDLOCK) WHERE AllocatedIncluded IS NOT NULL)
 THROW 51001,N''Đã phân bổ khách. Không thể quay lui tự động.'',1;
 ALTER TABLE dbo.BookingDetail DROP COLUMN AllocatedIncluded;');
COMMIT;
