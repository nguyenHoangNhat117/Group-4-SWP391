-- Run after online_room_reservations.sql on the application database.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH(N'dbo.RoomType', N'MaxInfants') IS NULL
    ALTER TABLE dbo.RoomType ADD MaxInfants int NOT NULL
        CONSTRAINT DF_RoomType_MaxInfants DEFAULT (0);
IF COL_LENGTH(N'dbo.RoomType', N'ChildSurchargePerNight') IS NULL
    ALTER TABLE dbo.RoomType ADD ChildSurchargePerNight decimal(18,2) NOT NULL
        CONSTRAINT DF_RoomType_ChildSurcharge DEFAULT (0);
IF COL_LENGTH(N'dbo.RoomType', N'MaxTotalGuests') IS NULL
BEGIN
    ALTER TABLE dbo.RoomType ADD MaxTotalGuests int NULL;
    EXEC sys.sp_executesql N'
        UPDATE dbo.RoomType SET MaxTotalGuests = Capacity + MaxChildren;
        ALTER TABLE dbo.RoomType ALTER COLUMN MaxTotalGuests int NOT NULL;';
END;
IF OBJECT_ID(N'dbo.CK_RoomType_OnlineParty', N'C') IS NOT NULL
    ALTER TABLE dbo.RoomType DROP CONSTRAINT CK_RoomType_OnlineParty;

IF OBJECT_ID(N'dbo.CK_RoomType_OnlinePartyCapacity', N'C') IS NULL
    EXEC sys.sp_executesql N'
        UPDATE dbo.RoomType SET MaxTotalGuests = CONVERT(bigint, Capacity) + MaxChildren
        WHERE MaxTotalGuests > CONVERT(bigint, Capacity) + MaxChildren;

        ALTER TABLE dbo.RoomType WITH CHECK ADD CONSTRAINT CK_RoomType_OnlinePartyCapacity
        CHECK (MaxInfants >= 0 AND ChildSurchargePerNight >= 0
            AND ChildSurchargePerNight = FLOOR(ChildSurchargePerNight)
            AND MaxTotalGuests >= Capacity
            AND MaxTotalGuests <= CONVERT(bigint, Capacity) + MaxChildren);';

IF COL_LENGTH(N'dbo.Booking', N'Infants') IS NULL
    ALTER TABLE dbo.Booking ADD Infants int NULL
        CONSTRAINT CK_Booking_Infants CHECK (Infants >= 0);
IF COL_LENGTH(N'dbo.Booking', N'BookingConsentAt') IS NULL
    ALTER TABLE dbo.Booking ADD BookingConsentAt datetime2(7) NULL;

IF COL_LENGTH(N'dbo.BookingDetail', N'BookedInfants') IS NULL
    ALTER TABLE dbo.BookingDetail ADD BookedInfants int NULL;
IF COL_LENGTH(N'dbo.BookingDetail', N'ChargedChildren') IS NULL
    ALTER TABLE dbo.BookingDetail ADD ChargedChildren int NULL;
IF COL_LENGTH(N'dbo.BookingDetail', N'ChildSurchargePerNight') IS NULL
    ALTER TABLE dbo.BookingDetail ADD ChildSurchargePerNight decimal(18,2) NULL;

IF OBJECT_ID(N'dbo.CK_BookingDetail_OnlineParty', N'C') IS NULL
BEGIN
    IF OBJECT_ID(N'dbo.CK_BookingDetail_BookedParty', N'C') IS NOT NULL
        ALTER TABLE dbo.BookingDetail DROP CONSTRAINT CK_BookingDetail_BookedParty;

    EXEC sys.sp_executesql N'ALTER TABLE dbo.BookingDetail WITH CHECK ADD CONSTRAINT CK_BookingDetail_OnlineParty
        CHECK (
            (BookedInfants IS NULL AND ChargedChildren IS NULL AND ChildSurchargePerNight IS NULL
                AND ((BookedAdults IS NULL AND BookedChildren IS NULL)
                    OR (BookedAdults IS NOT NULL AND BookedChildren IS NOT NULL
                        AND BookedAdults > 0 AND BookedChildren >= 0
                        AND GuestCount = CONVERT(bigint, BookedAdults) + BookedChildren)))
            OR (BookedAdults IS NOT NULL AND BookedChildren IS NOT NULL AND BookedInfants IS NOT NULL
                AND ChargedChildren IS NOT NULL AND ChildSurchargePerNight IS NOT NULL
                AND BookedAdults > 0 AND BookedChildren >= 0 AND BookedInfants >= 0
                AND GuestCount = CONVERT(bigint, BookedAdults) + BookedChildren + BookedInfants
                AND ChargedChildren BETWEEN 0 AND BookedChildren
                AND ChildSurchargePerNight BETWEEN 0 AND PricePerNight
                AND (ChargedChildren > 0 OR ChildSurchargePerNight = 0)));';
END;

COMMIT TRANSACTION;
