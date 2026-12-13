SET XACT_ABORT ON;

IF COL_LENGTH(N'dbo.RoomFloor', N'IsActive') IS NULL
   OR OBJECT_ID(N'dbo.RoomMaintenance', N'U') IS NULL
    THROW 51042, N'Run room_operations.sql in the application database before room_lifecycle.sql.', 1;

IF COL_LENGTH(N'dbo.BookingDetail', N'RoomTypeID') IS NULL
   OR COL_LENGTH(N'dbo.BookingDetail', N'IsProvisionalRoom') IS NULL
    THROW 51043, N'Apply the booking detail and online room reservation migrations before room_lifecycle.sql.', 1;

BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.BookingDetail', N'BookedRoomTypeName') IS NULL
        ALTER TABLE dbo.BookingDetail ADD BookedRoomTypeName nvarchar(255) NULL;
    IF COL_LENGTH(N'dbo.BookingDetail', N'AssignedRoomNumber') IS NULL
        ALTER TABLE dbo.BookingDetail ADD AssignedRoomNumber int NULL;
    IF COL_LENGTH(N'dbo.RoomMaintenance', N'EndedAt') IS NULL
        ALTER TABLE dbo.RoomMaintenance ADD EndedAt datetime2 NULL;

    -- Recover details that predate snapshots from the references still present at migration time.
    EXEC sys.sp_executesql N'
        UPDATE d SET RoomTypeID=COALESCE(d.RoomTypeID,r.RoomTypeID),
            BookedRoomTypeName=COALESCE(d.BookedRoomTypeName,t.Name),
            AssignedRoomNumber=COALESCE(d.AssignedRoomNumber,CASE WHEN d.IsProvisionalRoom=0 THEN d.RoomNumber END)
        FROM dbo.BookingDetail d
        LEFT JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber
        LEFT JOIN dbo.RoomType t ON t.RoomTypeID=COALESCE(d.RoomTypeID,r.RoomTypeID)
        WHERE (d.RoomTypeID IS NULL AND r.RoomTypeID IS NOT NULL)
           OR (d.BookedRoomTypeName IS NULL AND t.Name IS NOT NULL)
           OR (d.AssignedRoomNumber IS NULL AND d.IsProvisionalRoom=0 AND d.RoomNumber IS NOT NULL);';

    -- Compile these statements only after the prerequisite column has been checked.
    EXEC sys.sp_executesql N'
        INSERT dbo.RoomFloor(FloorNumber, MaxRooms, IsActive)
        SELECT v.FloorNumber, 10, 1 FROM (VALUES(1),(2),(3),(4),(5),(6)) v(FloorNumber)
        WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomFloor f WHERE f.FloorNumber=v.FloorNumber);

        UPDATE dbo.RoomFloor SET IsActive=1 WHERE FloorNumber BETWEEN 1 AND 6 AND IsActive=0;';

    COMMIT;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0 ROLLBACK;
    THROW;
END CATCH;
