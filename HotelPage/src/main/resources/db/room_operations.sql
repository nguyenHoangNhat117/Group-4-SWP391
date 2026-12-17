SET XACT_ABORT ON;

IF OBJECT_ID(N'dbo.Room', N'U') IS NULL
    THROW 51040, N'Expected dbo.Room. Select the application database before running room_operations.sql.', 1;

IF OBJECT_ID(N'dbo.RoomFloor', N'U') IS NULL OR COL_LENGTH(N'dbo.Room', N'FloorNumber') IS NULL
    THROW 51041, N'Room floor schema is missing. Check the database and permissions, then run room_management.sql first if needed.', 1;

BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.RoomFloor', N'IsActive') IS NULL
    BEGIN
        ALTER TABLE dbo.RoomFloor ADD IsActive bit NOT NULL
            CONSTRAINT DF_RoomFloor_IsActive DEFAULT (1);

        -- Preserve the floor list from the previous setup, including any floors that already have rooms.
        EXEC sys.sp_executesql N'
            UPDATE f SET IsActive=0
            FROM dbo.RoomFloor f
            WHERE f.MaxRooms=0 AND NOT EXISTS (
                SELECT 1 FROM dbo.Room r WHERE r.FloorNumber=f.FloorNumber
            );';
    END;

    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
