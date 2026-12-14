-- Apply once after room_operations.sql and room_lifecycle.sql.
-- Do not guess a reopening date for legacy rooms.
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;
    DECLARE @today date = CONVERT(date, DATEADD(minute,420,SYSUTCDATETIME()));
    IF EXISTS (
        SELECT 1 FROM dbo.Room r WITH (UPDLOCK,HOLDLOCK)
        WHERE r.Status='maintenance' AND NOT EXISTS (
            SELECT 1 FROM dbo.RoomMaintenance m
            WHERE m.RoomNumber=r.RoomNumber AND m.StartsOn<=@today AND m.ReopensOn>@today
              AND m.EndedAt IS NULL AND m.CancelledAt IS NULL))
        THROW 51001, 'Add a current RoomMaintenance period for each legacy maintenance room before migrating.', 1;

    UPDATE dbo.Room SET Status='available' WHERE Status='maintenance';
    IF OBJECT_ID(N'dbo.CK_Room_Status', N'C') IS NOT NULL
        ALTER TABLE dbo.Room DROP CONSTRAINT CK_Room_Status;
    ALTER TABLE dbo.Room WITH CHECK ADD CONSTRAINT CK_Room_Status
        CHECK (Status IN ('available','out_of_service'));

    -- Correct the original sixth-floor seed without overwriting other custom limits.
    UPDATE dbo.RoomFloor SET MaxRooms=10 WHERE FloorNumber=6 AND MaxRooms=1;
    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
