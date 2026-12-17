-- Back up the target database first. This removes historical equipment day rates.
-- Run after remove_stay_damage_rate.sql and remove_booking_equipment.sql.
SET XACT_ABORT ON;
IF OBJECT_ID(N'dbo.BookingDetail', N'U') IS NULL
    OR OBJECT_ID(N'dbo.RoomFloor', N'U') IS NULL
    OR OBJECT_ID(N'dbo.Equipment', N'U') IS NULL
    THROW 51260, 'Select the current hotel application database.', 1;
IF OBJECT_ID(N'dbo.StayDamageRate', N'U') IS NOT NULL
    OR OBJECT_ID(N'dbo.BookingEquipment', N'U') IS NOT NULL
    THROW 51261, 'Apply the two legacy table migrations first.', 1;

BEGIN TRY
    BEGIN TRANSACTION;

    -- Dynamic checks allow a repeat run after the columns have been removed.
    IF COL_LENGTH(N'dbo.BookingDetail', N'GuestName') IS NOT NULL
    BEGIN
        EXEC sys.sp_executesql N'
            IF EXISTS (SELECT 1 FROM dbo.BookingDetail WITH (TABLOCKX,HOLDLOCK)
                       WHERE GuestName IS NOT NULL)
                THROW 51262, ''Guest names exist. Preserve and review them before proceeding.'', 1;';
        ALTER TABLE dbo.BookingDetail DROP COLUMN GuestName;
    END;

    IF COL_LENGTH(N'dbo.RoomFloor', N'RequiredRoomTypeID') IS NOT NULL
    BEGIN
        EXEC sys.sp_executesql N'
            IF EXISTS (SELECT 1 FROM dbo.RoomFloor WITH (TABLOCKX,HOLDLOCK)
                       WHERE RequiredRoomTypeID IS NOT NULL)
                THROW 51263, ''Floor assignments exist. Review them before proceeding.'', 1;';
        ALTER TABLE dbo.RoomFloor DROP CONSTRAINT IF EXISTS FK_RoomFloor_RoomType;
        ALTER TABLE dbo.RoomFloor DROP CONSTRAINT IF EXISTS CK_RoomFloor_Layout;
        ALTER TABLE dbo.RoomFloor DROP COLUMN RequiredRoomTypeID;
        ALTER TABLE dbo.RoomFloor WITH CHECK ADD CONSTRAINT CK_RoomFloor_Layout
            CHECK (FloorNumber BETWEEN 1 AND 9 AND MaxRooms BETWEEN 0 AND 99);
    END;

    IF COL_LENGTH(N'dbo.Equipment', N'DailyRentalPrice') IS NOT NULL
    BEGIN
        ALTER TABLE dbo.Equipment DROP CONSTRAINT IF EXISTS CK_Equipment_DailyRentalPrice;
        ALTER TABLE dbo.Equipment DROP COLUMN DailyRentalPrice;
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
