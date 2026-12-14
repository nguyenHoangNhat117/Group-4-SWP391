-- Dừng ứng dụng, lưu bản sao trước khi quay lui. Không bỏ dữ liệu từng phòng đang sử dụng.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.BookingDetail','StayStartedAt') IS NOT NULL
BEGIN
    EXEC(N'IF EXISTS (SELECT 1 FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID
        WHERE d.HandedBackAt IS NOT NULL OR d.ArrivalUntil IS NOT NULL OR d.MissedAt IS NOT NULL
        OR (b.Status=''checked_in'' AND (d.StayStartedAt IS NULL OR d.StayEndedAt IS NOT NULL OR d.ExtensionToken IS NOT NULL))
        OR (d.StayStartedAt IS NOT NULL AND d.StayStartedAt<>b.ActualCheckInAt)
        OR EXISTS (SELECT 1 FROM dbo.BookingDetail s WHERE s.BookingID=d.BookingID AND s.CheckOutDate<>d.CheckOutDate))
        THROW 51002,N''Có lịch sử riêng từng phòng. Cần đối chiếu trước khi quay lui.'',1;');
    ALTER TABLE dbo.BookingDetail DROP COLUMN StayStartedAt,HandedBackAt,StayEndedAt,ArrivalUntil,MissedAt,MissedReduction,MissedCredit,ExtensionToken;
END;
IF COL_LENGTH('dbo.Booking','FolioOwner') IS NOT NULL
BEGIN
    EXEC(N'IF EXISTS(SELECT 1 FROM Booking WHERE FolioOwner IS NOT NULL OR ExtensionReview=1 OR FolioReason IS NOT NULL) THROW 51003,N''Còn hồ sơ mở.'',1;');
    ALTER TABLE dbo.Booking DROP COLUMN ExtensionReview,FolioOwner,FolioDue,FolioReason;
END;
IF COL_LENGTH('dbo.StayCharge','DisputedAt') IS NOT NULL
BEGIN
    EXEC(N'IF EXISTS(SELECT 1 FROM StayCharge WHERE GuestResponse IS NOT NULL) THROW 51004,N''Có phản hồi khách.'',1;');
    ALTER TABLE dbo.StayCharge DROP COLUMN DisputedAt,GuestResponse;
END;
COMMIT;
