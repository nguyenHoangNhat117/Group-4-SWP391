-- Run against HotelDB after room_management.sql.
-- 0 previews the mapping. Change to 1 to apply it.
DECLARE @Apply bit = 0;

IF @@TRANCOUNT <> 0
BEGIN
    RAISERROR(N'Run this script outside an existing transaction.', 16, 1);
    RETURN;
END;

SET NOCOUNT ON;
SET XACT_ABORT ON;

DECLARE @Rooms TABLE (
    RoomNumber int NOT NULL PRIMARY KEY,
    FloorNumber tinyint NULL
);
DECLARE @Renumber TABLE (
    OldRoomNumber int NOT NULL PRIMARY KEY,
    NewRoomNumber int NOT NULL UNIQUE,
    FloorNumber tinyint NOT NULL
);

BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.Room', N'FloorNumber') IS NULL
        OR COLUMNPROPERTY(OBJECT_ID(N'dbo.Room'), N'RoomNumber', 'IsIdentity') <> 0
        OR OBJECT_ID(N'dbo.RoomFloor', N'U') IS NULL
        OR OBJECT_ID(N'dbo.RoomAmenityOverride', N'U') IS NULL
        THROW 51010, 'Apply room_management.sql first.', 1;

    DECLARE @RoomObjectId int = OBJECT_ID(N'dbo.Room');
    DECLARE @RoomNumberColumnId int = COLUMNPROPERTY(@RoomObjectId, N'RoomNumber', 'ColumnId');
    IF NOT EXISTS (
        SELECT 1
        FROM sys.foreign_key_columns fc
        WHERE fc.parent_object_id = OBJECT_ID(N'dbo.BookingDetail')
          AND fc.parent_column_id = COLUMNPROPERTY(fc.parent_object_id, N'RoomNumber', 'ColumnId')
          AND fc.referenced_object_id = @RoomObjectId
          AND fc.referenced_column_id = @RoomNumberColumnId
    )
        THROW 51011, 'BookingDetail must reference Room.RoomNumber before renumbering.', 1;

    IF EXISTS (
        SELECT 1
        FROM sys.foreign_keys fk
        JOIN sys.foreign_key_columns fc ON fc.constraint_object_id = fk.object_id
        WHERE fc.referenced_object_id = @RoomObjectId
          AND fc.referenced_column_id = @RoomNumberColumnId
          AND (fk.update_referential_action <> 1 OR fk.is_disabled = 1 OR fk.is_not_trusted = 1)
    )
        THROW 51012, 'All RoomNumber foreign keys must be trusted, enabled and use ON UPDATE CASCADE.', 1;

    -- Take locks in the same order as the app's room management transactions.
    DECLARE @FloorCount int;
    SELECT @FloorCount = COUNT(*) FROM dbo.RoomFloor WITH (UPDLOCK, HOLDLOCK);
    IF NOT EXISTS (SELECT 1 FROM dbo.RoomFloor WHERE MaxRooms > 0)
        THROW 51013, 'The hotel must have an active floor.', 1;

    INSERT @Rooms (RoomNumber, FloorNumber)
    SELECT RoomNumber, FloorNumber FROM dbo.Room WITH (TABLOCKX, HOLDLOCK);

    ;WITH Digits AS (
        SELECT digit FROM (VALUES (0),(1),(2),(3),(4),(5),(6),(7),(8),(9)) AS d(digit)
    ), Mismatched AS (
        SELECT RoomNumber, FloorNumber,
               ROW_NUMBER() OVER (PARTITION BY FloorNumber ORDER BY RoomNumber) AS Position
        FROM @Rooms
        WHERE FloorNumber IS NOT NULL
          AND RoomNumber NOT BETWEEN FloorNumber * 100 + 1 AND FloorNumber * 100 + 99
    ), AvailableNumbers AS (
        SELECT f.FloorNumber, n.RoomNumber,
               ROW_NUMBER() OVER (PARTITION BY f.FloorNumber ORDER BY n.RoomNumber) AS Position
        FROM dbo.RoomFloor f
        CROSS JOIN Digits tens
        CROSS JOIN Digits units
        CROSS APPLY (VALUES (f.FloorNumber * 100 + tens.digit * 10 + units.digit)) AS n(RoomNumber)
        WHERE f.MaxRooms > 0 AND (tens.digit <> 0 OR units.digit <> 0)
          AND NOT EXISTS (SELECT 1 FROM @Rooms r WHERE r.RoomNumber = n.RoomNumber)
    )
    INSERT @Renumber (OldRoomNumber, NewRoomNumber, FloorNumber)
    SELECT m.RoomNumber, a.RoomNumber, m.FloorNumber
    FROM Mismatched m
    JOIN AvailableNumbers a ON a.FloorNumber = m.FloorNumber AND a.Position = m.Position;

    DECLARE @Count int = @@ROWCOUNT;
    IF @Count <> (
        SELECT COUNT(*) FROM @Rooms
        WHERE FloorNumber IS NOT NULL
          AND RoomNumber NOT BETWEEN FloorNumber * 100 + 1 AND FloorNumber * 100 + 99
    )
        THROW 51014, 'There are not enough unused room numbers for this renumbering.', 1;

    IF @Apply = 1 AND @Count > 0
    BEGIN
        UPDATE r SET RoomNumber = n.NewRoomNumber
        FROM dbo.Room r
        JOIN @Renumber n ON n.OldRoomNumber = r.RoomNumber;

        IF @@ROWCOUNT <> @Count
            THROW 51015, 'Unexpected number of rooms updated. Changes were rolled back.', 1;
    END;

    COMMIT;

    SELECT DB_NAME() AS DatabaseName, @Apply AS ApplyChanges, @Count AS RoomsToRenumber;
    SELECT FloorNumber, OldRoomNumber, NewRoomNumber FROM @Renumber ORDER BY FloorNumber, OldRoomNumber;
    SELECT RoomNumber AS RoomWithoutFloor FROM @Rooms WHERE FloorNumber IS NULL ORDER BY RoomNumber;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK;
    THROW;
END CATCH;
