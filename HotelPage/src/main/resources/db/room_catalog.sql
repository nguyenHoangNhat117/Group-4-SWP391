-- Run in the hotel database. This migration is safe to run again.
SET NOCOUNT ON;
SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    CREATE TABLE #RoomCatalogTypes (
        LegacyName nvarchar(50) COLLATE DATABASE_DEFAULT, Name nvarchar(50) COLLATE DATABASE_DEFAULT PRIMARY KEY,
        Description nvarchar(500),
        Price decimal(18,2), Beds int, Capacity int
    );
    INSERT #RoomCatalogTypes VALUES
        (N'Standard Room', N'Deluxe City View', N'Không gian nghỉ dưỡng với thiết kế đương đại, cửa sổ kính tràn viền mang lại ánh sáng tự nhiên và tầm nhìn thoáng đãng ra thành phố.', 2500000, 1, 2),
        (N'Junior Suite', N'Premium Ocean View', N'Tọa lạc tại các tầng cao nhất của khách sạn, mang đến không gian yên tĩnh tuyệt đối cùng đặc quyền truy cập Club Lounge riêng biệt.', 4000000, 1, 2),
        (N'VIP Room', N'Executive Club Room', N'Trải nghiệm đẳng cấp thương gia với không gian làm việc rộng rãi, trang thiết bị tối tân và đặc quyền truy cập khu vực Club Lounge.', 6500000, 1, 2),
        (N'Family Suite', N'Grand Family Suite', N'Không gian mở hoàn hảo cho gia đình với phòng khách tách biệt và phòng ngủ riêng tư, đầy đủ tiện nghi giải trí cao cấp nhất.', 12000000, 2, 4),
        (N'Presidential Suite', N'Presidential Suite (Phòng Tổng Thống)', N'Đỉnh cao của sự xa hoa, tọa lạc tại góc đẹp nhất của khách sạn với tầm nhìn Panorama 270 độ. Được thiết kế dành riêng cho giới tinh hoa, nguyên thủ quốc gia hoặc các ngôi sao hạng A.', 50000000, 1, 2);

    IF EXISTS (
        SELECT cfg.Name FROM #RoomCatalogTypes cfg JOIN dbo.RoomType t WITH (UPDLOCK,HOLDLOCK)
            ON t.Name IN (cfg.Name, cfg.LegacyName)
        GROUP BY cfg.Name HAVING COUNT(*) > 1
    )
        THROW 51000, 'A catalog name matches more than one room type. Resolve the duplicate before migrating.', 1;

    -- Schema cũ suy loại từ phòng. Đơn chưa xếp dùng loại đã lưu.
    DECLARE @detailRoomType nvarchar(80) =
        CASE WHEN COL_LENGTH(N'dbo.BookingDetail', N'RoomTypeID') IS NULL
             THEN N'r.RoomTypeID' ELSE N'COALESCE(d.RoomTypeID,r.RoomTypeID)' END;
    DECLARE @checkCapacity nvarchar(max) = N'
        IF EXISTS (
            SELECT 1 FROM dbo.BookingDetail d
            JOIN dbo.Booking b ON b.BookingID=d.BookingID
            LEFT JOIN dbo.Room r ON r.RoomNumber=d.RoomNumber
            JOIN dbo.RoomType t ON t.RoomTypeID=' + @detailRoomType + N'
            JOIN #RoomCatalogTypes cfg ON t.Name IN (cfg.Name,cfg.LegacyName)
            WHERE d.GuestCount>cfg.Capacity AND (
                b.Status=''checked_in'' OR (b.Status IN (''pending'',''confirmed'')
                AND d.CheckOutDate>CAST(SYSUTCDATETIME() AT TIME ZONE ''UTC'' AT TIME ZONE ''SE Asia Standard Time'' AS date))
            )
        )
            THROW 51001, ''An active booking exceeds the new room capacity. Reassign it before migrating.'', 1;';
    EXEC sys.sp_executesql @checkCapacity;

    IF COL_LENGTH(N'dbo.RoomType', N'MaxTotalGuests') IS NOT NULL
        EXEC sys.sp_executesql N'
            UPDATE t SET Name=cfg.Name, Description=cfg.Description, PricePerNight=cfg.Price,
                Beds=cfg.Beds, Capacity=cfg.Capacity,
                MaxTotalGuests=cfg.Capacity+(t.MaxTotalGuests-t.Capacity)
            FROM dbo.RoomType t JOIN #RoomCatalogTypes cfg ON t.Name IN (cfg.Name, cfg.LegacyName);

            INSERT dbo.RoomType (Name,Description,PricePerNight,Beds,Capacity,MaxTotalGuests,Picture,IsActive)
            SELECT cfg.Name,cfg.Description,cfg.Price,cfg.Beds,cfg.Capacity,cfg.Capacity,N''roomType/VipProMaxRoom.jpg'',1
            FROM #RoomCatalogTypes cfg
            WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomType t WHERE t.Name=cfg.Name);';
    ELSE
    BEGIN
        UPDATE t SET Name=cfg.Name, Description=cfg.Description, PricePerNight=cfg.Price,
            Beds=cfg.Beds, Capacity=cfg.Capacity
        FROM dbo.RoomType t JOIN #RoomCatalogTypes cfg ON t.Name IN (cfg.Name, cfg.LegacyName);

        INSERT dbo.RoomType (Name,Description,PricePerNight,Beds,Capacity,Picture,IsActive)
        SELECT cfg.Name,cfg.Description,cfg.Price,cfg.Beds,cfg.Capacity,N'roomType/VipProMaxRoom.jpg',1
        FROM #RoomCatalogTypes cfg
        WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomType t WHERE t.Name=cfg.Name);
    END;

    UPDATE dbo.RoomType SET IsActive=0 WHERE Name IN (N'QA Family',N'QA Standard');

    DROP TABLE #RoomCatalogTypes;
    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF XACT_STATE()<>0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
