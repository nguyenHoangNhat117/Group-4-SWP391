-- SQL Server. Chạy một lần trước khi triển khai bản Java mới, khi đã dừng ứng dụng.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.StayCharge','U') IS NULL OR COL_LENGTH('dbo.Booking','StayExtensionKey') IS NULL
    THROW 51001,N'Cần cài stay_charges.sql và stay_extension.sql trước.',1;
IF COL_LENGTH('dbo.BookingDetail','StayStartedAt') IS NULL
BEGIN
    ALTER TABLE dbo.BookingDetail ADD
        StayStartedAt datetime2(7) NULL, HandedBackAt datetime2(7) NULL,
        StayEndedAt datetime2(7) NULL, ArrivalUntil datetime2(7) NULL,
        MissedAt datetime2(7) NULL, MissedReduction decimal(18,2) NULL, MissedCredit decimal(18,2) NULL,
        ExtensionToken varchar(36) NULL;
    -- Dữ liệu cũ thiếu giờ nhận dùng 14 giờ địa phương của ngày đến chỉ để xác định đã nhận.
    EXEC(N'UPDATE d SET StayStartedAt=COALESCE(b.ActualCheckInAt,DATEADD(hour,7,CAST(d.CheckInDate AS datetime2))),
        StayEndedAt=CASE WHEN b.Status IN (''checked_out'',''completed'') THEN b.ActualCheckOutAt END,
        ExtensionToken=b.StayExtensionKey
        FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID
        WHERE b.Status IN (''checked_in'',''checked_out'',''completed'')');
END;
IF COL_LENGTH('dbo.Booking','FolioOwner') IS NULL
    ALTER TABLE dbo.Booking ADD ExtensionReview bit NULL, FolioOwner int NULL, FolioDue date NULL, FolioReason nvarchar(300) NULL;
IF COL_LENGTH('dbo.StayCharge','DisputedAt') IS NULL
    ALTER TABLE dbo.StayCharge ADD DisputedAt datetime2 NULL, GuestResponse nvarchar(250) NULL;
COMMIT;
