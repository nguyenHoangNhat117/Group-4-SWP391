-- Online bookings hold a category until check-in. Safe to run more than once.
-- Do not change a physical stay, an explicit assignment, or an offline booking.
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;
    IF EXISTS (
        SELECT 1 FROM dbo.BookingDetail d WITH (UPDLOCK,HOLDLOCK)
        JOIN dbo.Booking b ON b.BookingID=d.BookingID
        WHERE b.CreatedByUserID IS NULL AND d.IsProvisionalRoom=1
          AND (d.RoomTypeID IS NULL OR d.AssignedRoomNumber IS NOT NULL
               OR d.StayStartedAt IS NOT NULL OR d.StayEndedAt IS NOT NULL)
    )
        THROW 51001, 'Review ambiguous provisional room records before migration.', 1;

    UPDATE d SET RoomNumber=NULL, IsProvisionalRoom=0
    FROM dbo.BookingDetail d
    JOIN dbo.Booking b ON b.BookingID=d.BookingID
    WHERE b.CreatedByUserID IS NULL AND d.IsProvisionalRoom=1
      AND d.RoomTypeID IS NOT NULL AND d.AssignedRoomNumber IS NULL
      AND d.StayStartedAt IS NULL AND d.StayEndedAt IS NULL;
    SELECT @@ROWCOUNT AS ConvertedDetails;
    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
GO
