-- Apply once after room_operations.sql and room_lifecycle.sql.
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;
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
