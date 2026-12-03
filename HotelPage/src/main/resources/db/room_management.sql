-- Run after importing the hotel database and applying amenity_status.sql.
SET XACT_ABORT ON;
BEGIN TRY
    BEGIN TRANSACTION;

    IF COLUMNPROPERTY(OBJECT_ID(N'dbo.Room'), N'RoomNumber', 'IsIdentity') = 1
    BEGIN
        DECLARE @roomForeignKeys TABLE (
            FKName sysname, TableName nvarchar(517), ColumnName sysname,
            ColumnCount int, DeleteAction tinyint
        );
        INSERT @roomForeignKeys
        SELECT fk.name, QUOTENAME(s.name) + N'.' + QUOTENAME(t.name), MAX(c.name),
               COUNT(*), fk.delete_referential_action
        FROM sys.foreign_keys fk
        JOIN sys.foreign_key_columns fc ON fc.constraint_object_id = fk.object_id
        JOIN sys.tables t ON t.object_id = fk.parent_object_id
        JOIN sys.schemas s ON s.schema_id = t.schema_id
        JOIN sys.columns c ON c.object_id = t.object_id AND c.column_id = fc.parent_column_id
        WHERE fk.referenced_object_id = OBJECT_ID(N'dbo.Room')
        GROUP BY fk.name, s.name, t.name, fk.delete_referential_action;

        IF EXISTS (SELECT 1 FROM @roomForeignKeys WHERE ColumnCount <> 1 OR DeleteAction <> 0)
            THROW 51000, 'Unsupported Room foreign key. Review the room management migration.', 1;

        DECLARE @sql nvarchar(max), @primaryKey sysname;
        SELECT @primaryKey = name FROM sys.key_constraints
        WHERE parent_object_id = OBJECT_ID(N'dbo.Room') AND type = 'PK';

        SELECT @sql = STRING_AGG(CONVERT(nvarchar(max),
            N'ALTER TABLE ' + TableName + N' DROP CONSTRAINT ' + QUOTENAME(FKName) + N';'), NCHAR(10))
        FROM @roomForeignKeys;
        IF @sql IS NOT NULL EXEC sys.sp_executesql @sql;

        ALTER TABLE dbo.Room ADD EditableRoomNumber int NULL;
        EXEC sys.sp_executesql N'UPDATE dbo.Room SET EditableRoomNumber = RoomNumber;
            ALTER TABLE dbo.Room ALTER COLUMN EditableRoomNumber int NOT NULL;';
        SET @sql = N'ALTER TABLE dbo.Room DROP CONSTRAINT ' + QUOTENAME(@primaryKey) + N';';
        EXEC sys.sp_executesql @sql;
        ALTER TABLE dbo.Room DROP COLUMN RoomNumber;
        EXEC sys.sp_rename N'dbo.Room.EditableRoomNumber', N'RoomNumber', N'COLUMN';
        EXEC sys.sp_executesql N'ALTER TABLE dbo.Room ADD CONSTRAINT PK_Room PRIMARY KEY (RoomNumber);
            ALTER TABLE dbo.Room ADD CONSTRAINT CK_Room_PositiveNumber CHECK (RoomNumber > 0);';

        -- Some database dumps have duplicate foreign keys for RoomServiceEvent.
        SELECT @sql = STRING_AGG(CONVERT(nvarchar(max),
            N'ALTER TABLE ' + TableName + N' WITH CHECK ADD CONSTRAINT ' + QUOTENAME(FKName)
            + N' FOREIGN KEY (' + QUOTENAME(ColumnName)
            + N') REFERENCES dbo.Room(RoomNumber) ON UPDATE CASCADE;'), NCHAR(10))
        FROM (SELECT TableName, ColumnName, MIN(FKName) AS FKName
              FROM @roomForeignKeys GROUP BY TableName, ColumnName) fk;
        IF @sql IS NOT NULL EXEC sys.sp_executesql @sql;
    END;

    IF OBJECT_ID(N'dbo.RoomFloor', N'U') IS NULL
    BEGIN
        DECLARE @suiteType int;
        SELECT @suiteType = MIN(RoomTypeID) FROM dbo.RoomType
        WHERE Name = N'Presidential Suite'
        HAVING COUNT(*) = 1;
        IF @suiteType IS NULL
            THROW 51001, 'Configure exactly one Presidential Suite room type before running this migration.', 1;

        CREATE TABLE dbo.RoomFloor (
            FloorNumber tinyint NOT NULL CONSTRAINT PK_RoomFloor PRIMARY KEY,
            MaxRooms int NOT NULL,
            RequiredRoomTypeID int NULL CONSTRAINT FK_RoomFloor_RoomType REFERENCES dbo.RoomType(RoomTypeID),
            CONSTRAINT CK_RoomFloor_Layout CHECK (
                (FloorNumber BETWEEN 1 AND 4 AND MaxRooms = 10 AND RequiredRoomTypeID IS NULL)
                OR (FloorNumber = 5 AND MaxRooms = 1 AND RequiredRoomTypeID IS NOT NULL))
        );
        INSERT dbo.RoomFloor (FloorNumber, MaxRooms, RequiredRoomTypeID)
        VALUES (1,10,NULL), (2,10,NULL), (3,10,NULL), (4,10,NULL), (5,1,@suiteType);

        IF COL_LENGTH(N'dbo.Room', N'FloorNumber') IS NULL
        BEGIN
            -- The sequential room numbers in the dump do not encode the physical floor.
            ALTER TABLE dbo.Room ADD FloorNumber tinyint NULL;
            EXEC sys.sp_executesql N'
                IF (SELECT COUNT(*) FROM dbo.Room WHERE RoomTypeID = @suiteType) = 1
                    UPDATE dbo.Room SET FloorNumber = 5 WHERE RoomTypeID = @suiteType;',
                N'@suiteType int', @suiteType;
        END
        ELSE IF COL_LENGTH(N'dbo.Room', N'RoomSequence') IS NOT NULL
        BEGIN
            -- Older local installs experimented with a second room number derived from the floor.
            -- Keep the assigned floors and the canonical RoomNumber used by bookings.
            DROP INDEX IF EXISTS UX_Room_RoomCode ON dbo.Room;
            ALTER TABLE dbo.Room DROP CONSTRAINT IF EXISTS CK_Room_PhysicalNumber;
            ALTER TABLE dbo.Room DROP COLUMN RoomCode, RoomSequence;
        END;

        EXEC sys.sp_executesql N'ALTER TABLE dbo.Room WITH CHECK ADD CONSTRAINT FK_Room_RoomFloor
            FOREIGN KEY (FloorNumber) REFERENCES dbo.RoomFloor(FloorNumber);';
    END;

    IF OBJECT_ID(N'dbo.RoomAmenityOverride', N'U') IS NULL
        CREATE TABLE dbo.RoomAmenityOverride (
            RoomNumber int NOT NULL CONSTRAINT FK_RoomAmenityOverride_Room
                REFERENCES dbo.Room(RoomNumber) ON UPDATE CASCADE ON DELETE CASCADE,
            AmenityID int NOT NULL CONSTRAINT FK_RoomAmenityOverride_Amenity REFERENCES dbo.Amenity(AmenityID),
            Included bit NOT NULL,
            CONSTRAINT PK_RoomAmenityOverride PRIMARY KEY (RoomNumber, AmenityID)
        );

    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
