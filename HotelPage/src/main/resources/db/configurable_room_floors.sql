-- Run after room_management.sql. Existing floor and room assignments are preserved.
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;

    IF OBJECT_ID(N'dbo.RoomFloor', N'U') IS NULL
        THROW 51020, 'Run room_management.sql first.', 1;

    ALTER TABLE dbo.RoomFloor DROP CONSTRAINT IF EXISTS CK_RoomFloor_Layout;
    ALTER TABLE dbo.RoomFloor WITH CHECK ADD CONSTRAINT CK_RoomFloor_Layout CHECK (
        (FloorNumber BETWEEN 1 AND 9 AND FloorNumber <> 5
            AND MaxRooms BETWEEN 0 AND 99 AND RequiredRoomTypeID IS NULL)
        OR (FloorNumber = 5 AND MaxRooms BETWEEN 0 AND 1 AND RequiredRoomTypeID IS NOT NULL)
    );

    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
