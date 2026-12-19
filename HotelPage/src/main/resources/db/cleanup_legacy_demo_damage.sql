-- Clean the obsolete demo-only compensation record from the 17.12 dataset.
-- Apply after room_operations_v2.sql. Do not change a real pending claim.
SET XACT_ABORT ON;
SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET QUOTED_IDENTIFIER ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
BEGIN TRANSACTION;
IF EXISTS (SELECT 1 FROM dbo.StayCharge WITH(UPDLOCK,HOLDLOCK)
    WHERE ChargeID=19 AND BookingID=84 AND BookingDetailID=115 AND Kind='damage'
      AND Status='pending' AND Amount=0 AND Note LIKE N'DEMO:%')
BEGIN
    UPDATE dbo.StayCharge
    SET Status='rejected', UnitPrice=0, Amount=0, ReviewedBy=NULL,
        ReviewedAt=SYSUTCDATETIME(),
        ReviewNote=N'Đóng hồ sơ demo cũ khi chuyển sang bồi thường theo giá cấu hình; không phát sinh tiền khách.'
    WHERE ChargeID=19 AND BookingID=84 AND BookingDetailID=115 AND Kind='damage'
      AND Status='pending' AND Amount=0 AND Note LIKE N'DEMO:%';

    -- The existing stay can be completed only when its normal settlement checks pass.
    UPDATE b SET Status='completed', FolioOwner=NULL, FolioDue=NULL, FolioReason=NULL
    FROM dbo.Booking b
    WHERE b.BookingID=84 AND b.Status='checked_out'
      AND COALESCE(b.ExtensionReview,0)=0 AND (b.FolioReason IS NULL OR b.FolioOwner IS NOT NULL)
      AND b.TotalPrice=(SELECT COALESCE(SUM(p.Amount-COALESCE(p.RefundedAmount,0)),0)
                        FROM dbo.Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='paid')
      AND NOT EXISTS (SELECT 1 FROM dbo.Payment p WHERE p.BookingID=b.BookingID AND p.PaymentStatus='pending')
      AND NOT EXISTS (SELECT 1 FROM dbo.CounterQrCheckout q WHERE q.BookingID=b.BookingID AND (q.Active=1 OR q.State='review'))
      AND NOT EXISTS (SELECT 1 FROM dbo.StayCharge s WHERE s.BookingID=b.BookingID AND (s.CancelState='pending' OR (s.Kind='damage' AND s.Status='pending')))
      AND NOT EXISTS (SELECT 1 FROM dbo.BookingDetail d WHERE d.BookingID=b.BookingID AND
          (d.StayEndedAt IS NULL AND d.MissedAt IS NULL OR d.MissedAt IS NOT NULL AND d.MissedReduction IS NULL))
      AND NOT EXISTS (SELECT 1 FROM dbo.RoomEquipmentInspection i JOIN dbo.BookingDetail d ON i.BookingDetailID=d.BookingDetailID
          WHERE d.BookingID=b.BookingID AND i.CheckedAt IS NULL);
END;
COMMIT TRANSACTION;
SELECT ChargeID,BookingID,Status,Amount FROM dbo.StayCharge WHERE ChargeID=19 AND BookingID=84;
SELECT COUNT(*) AS PendingDamage FROM dbo.StayCharge WHERE Kind='damage' AND Status='pending';
