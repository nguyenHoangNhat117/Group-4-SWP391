-- Stop the old application and back up the target database before running this script.
-- Only cancelled bookings may lose legacy rental lines. Keep all StayCharge entries.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.Booking', N'U') IS NULL OR OBJECT_ID(N'dbo.StayCharge', N'U') IS NULL
    THROW 51240, 'Select the hotel application database first.', 1;

IF OBJECT_ID(N'dbo.BookingEquipment', N'U') IS NOT NULL
BEGIN
    BEGIN TRY
        BEGIN TRANSACTION;
        IF EXISTS (
            SELECT 1
            FROM dbo.BookingEquipment e WITH (TABLOCKX, HOLDLOCK)
            LEFT JOIN dbo.BookingDetail d WITH (HOLDLOCK) ON d.BookingDetailID = e.BookingDetailID
            LEFT JOIN dbo.Booking b WITH (HOLDLOCK) ON b.BookingID = d.BookingID
            WHERE b.Status IS NULL OR b.Status <> N'cancelled'
        )
            THROW 51241, 'Non-cancelled or unlinked rentals found. Review these bookings before removal.', 1;

        DROP TABLE dbo.BookingEquipment;
        COMMIT TRANSACTION;
    END TRY
    BEGIN CATCH
        IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
        THROW;
    END CATCH;
END;
