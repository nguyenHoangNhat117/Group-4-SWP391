/*
    Migration Trang thiết bị cho HotelDB 4.12 đã cài các cập nhật hiện tại.
    Sao lưu database, mở file bằng SSMS và chạy toàn bộ file một lần.
    File có thể chạy lại trên cùng schema. Nếu tên database khác, sửa dòng USE.

    Triển khai cùng bản WAR danh mục mới. File gỡ ba bảng tiện nghi cũ sau khi
    hoàn tất danh mục thiết bị và giữ các bảng đặt phòng, thanh toán, thông báo.
    Chạy lại file để bổ sung mô tả và dữ liệu mẫu cho bản migration trước.
    Giá thuê và tồn kho bên dưới là dữ liệu mẫu. File chỉ thêm sản phẩm còn
    thiếu và điền mô tả trống, giữ nguyên giá, tồn kho và mô tả đã nhập.
*/
USE [HotelDB];

SET NOCOUNT ON;

IF @@TRANCOUNT <> 0
BEGIN
    EXEC sys.sp_executesql N'SET XACT_ABORT OFF;
        RAISERROR(N''Hãy chạy migration ngoài giao dịch đang mở.'', 16, 1);';
    RETURN;
END;

SET XACT_ABORT ON;

BEGIN TRY
    BEGIN TRANSACTION;

    IF COL_LENGTH(N'dbo.Booking', N'BookingID') IS NULL
        OR COL_LENGTH(N'dbo.Booking', N'Status') IS NULL
        OR COL_LENGTH(N'dbo.Booking', N'HoldExpiresAt') IS NULL
        OR COL_LENGTH(N'dbo.BookingDetail', N'BookingDetailID') IS NULL
        OR COL_LENGTH(N'dbo.BookingDetail', N'BookingID') IS NULL
        OR COL_LENGTH(N'dbo.BookingDetail', N'CheckInDate') IS NULL
        OR COL_LENGTH(N'dbo.BookingDetail', N'CheckOutDate') IS NULL
        THROW 51231, N'Schema đặt phòng hiện tại chưa tương thích với migration Trang thiết bị.', 1;

    DECLARE @ExpectedTables TABLE (TableName sysname PRIMARY KEY);
    INSERT @ExpectedTables (TableName)
    VALUES (N'EquipmentCategory'), (N'EquipmentBrand'), (N'Equipment'), (N'BookingEquipment');

    IF EXISTS (SELECT 1 FROM @ExpectedTables WHERE OBJECT_ID(N'dbo.' + TableName) IS NOT NULL)
    BEGIN
        IF EXISTS (SELECT 1 FROM @ExpectedTables WHERE OBJECT_ID(N'dbo.' + TableName, N'U') IS NULL)
            OR OBJECT_ID(N'dbo.UQ_Equipment_CategoryBrandName', N'UQ') IS NULL
            OR OBJECT_ID(N'dbo.CK_Equipment_StockQuantity', N'C') IS NULL
            OR OBJECT_ID(N'dbo.CK_Equipment_DailyRentalPrice', N'C') IS NULL
            OR OBJECT_ID(N'dbo.FK_BookingEquipment_BookingDetail', N'F') IS NULL
            OR OBJECT_ID(N'dbo.FK_BookingEquipment_Equipment', N'F') IS NULL
            OR OBJECT_ID(N'dbo.CK_BookingEquipment_RentalPeriod', N'C') IS NULL
            OR NOT EXISTS (
                SELECT 1
                FROM sys.indexes
                WHERE object_id = OBJECT_ID(N'dbo.BookingEquipment')
                  AND name = N'IX_BookingEquipment_Equipment_RentalStartDate'
            )
            THROW 51232, N'Đã có một phần schema Trang thiết bị hoặc tên bảng bị trùng. Migration chưa thay đổi dữ liệu.', 1;

    END
    ELSE
    BEGIN

        CREATE TABLE dbo.EquipmentCategory (
            EquipmentCategoryID int IDENTITY(1, 1) NOT NULL,
            Name nvarchar(100) NOT NULL,
            CONSTRAINT PK_EquipmentCategory PRIMARY KEY (EquipmentCategoryID),
            CONSTRAINT UQ_EquipmentCategory_Name UNIQUE (Name),
            CONSTRAINT CK_EquipmentCategory_Name CHECK (LEN(LTRIM(RTRIM(Name))) > 0)
        );

        CREATE TABLE dbo.EquipmentBrand (
            EquipmentBrandID int IDENTITY(1, 1) NOT NULL,
            Name nvarchar(100) NOT NULL,
            CONSTRAINT PK_EquipmentBrand PRIMARY KEY (EquipmentBrandID),
            CONSTRAINT UQ_EquipmentBrand_Name UNIQUE (Name),
            CONSTRAINT CK_EquipmentBrand_Name CHECK (LEN(LTRIM(RTRIM(Name))) > 0)
        );

        CREATE TABLE dbo.Equipment (
            EquipmentID int IDENTITY(1, 1) NOT NULL,
            EquipmentCategoryID int NOT NULL,
            EquipmentBrandID int NOT NULL,
            Name nvarchar(150) NOT NULL,
            Description nvarchar(500) NULL,
            StockQuantity int NOT NULL,
            DailyRentalPrice decimal(18, 2) NOT NULL,
            IsActive bit NOT NULL CONSTRAINT DF_Equipment_IsActive DEFAULT (1),
            CONSTRAINT PK_Equipment PRIMARY KEY (EquipmentID),
            CONSTRAINT UQ_Equipment_CategoryBrandName UNIQUE (EquipmentCategoryID, EquipmentBrandID, Name),
            CONSTRAINT FK_Equipment_Category FOREIGN KEY (EquipmentCategoryID)
                REFERENCES dbo.EquipmentCategory (EquipmentCategoryID),
            CONSTRAINT FK_Equipment_Brand FOREIGN KEY (EquipmentBrandID)
                REFERENCES dbo.EquipmentBrand (EquipmentBrandID),
            CONSTRAINT CK_Equipment_Name CHECK (LEN(LTRIM(RTRIM(Name))) > 0),
            CONSTRAINT CK_Equipment_StockQuantity CHECK (StockQuantity >= 0),
            CONSTRAINT CK_Equipment_DailyRentalPrice CHECK (DailyRentalPrice >= 0)
        );

        -- Mỗi dòng thuê gắn với một dòng phòng, kể cả khi chưa xếp số phòng thực tế.
        -- RentalEndDate là ngày trả và không tính vào số ngày thuê.
        -- Tên và giá thuê được lưu theo thời điểm chốt đơn.
        CREATE TABLE dbo.BookingEquipment (
            BookingDetailID int NOT NULL,
            EquipmentID int NOT NULL,
            EquipmentName nvarchar(150) NOT NULL,
            Quantity int NOT NULL,
            DailyRentalPrice decimal(18, 2) NOT NULL,
            RentalStartDate date NOT NULL,
            RentalEndDate date NOT NULL,
            CONSTRAINT PK_BookingEquipment PRIMARY KEY (BookingDetailID, EquipmentID),
            CONSTRAINT FK_BookingEquipment_BookingDetail FOREIGN KEY (BookingDetailID)
                REFERENCES dbo.BookingDetail (BookingDetailID),
            CONSTRAINT FK_BookingEquipment_Equipment FOREIGN KEY (EquipmentID)
                REFERENCES dbo.Equipment (EquipmentID),
            CONSTRAINT CK_BookingEquipment_Name CHECK (LEN(LTRIM(RTRIM(EquipmentName))) > 0),
            CONSTRAINT CK_BookingEquipment_Quantity CHECK (Quantity > 0),
            CONSTRAINT CK_BookingEquipment_DailyRentalPrice CHECK (DailyRentalPrice >= 0),
            CONSTRAINT CK_BookingEquipment_RentalPeriod CHECK (RentalEndDate > RentalStartDate)
        );

        -- Khi giữ tồn, code tra khoảng thuê cùng trạng thái và hạn giữ của Booking.
        -- StockQuantity là tổng số chiếc trong kho, không phải số còn lại của một ngày.
        CREATE INDEX IX_BookingEquipment_Equipment_RentalStartDate
            ON dbo.BookingEquipment (EquipmentID, RentalStartDate)
            INCLUDE (RentalEndDate, Quantity);
    END;

    IF COL_LENGTH(N'dbo.Equipment', N'Description') IS NULL
        ALTER TABLE dbo.Equipment ADD Description nvarchar(500) NULL;

    IF COL_LENGTH(N'dbo.EquipmentCategory', N'PhotoSlot') IS NULL
        ALTER TABLE dbo.EquipmentCategory ADD PhotoSlot tinyint NULL
            CONSTRAINT CK_EquipmentCategory_PhotoSlot CHECK (PhotoSlot BETWEEN 0 AND 11);

    IF COL_LENGTH(N'dbo.Equipment', N'PhotoSlot') IS NULL
        ALTER TABLE dbo.Equipment ADD PhotoSlot tinyint NULL
            CONSTRAINT CK_Equipment_PhotoSlot CHECK (PhotoSlot BETWEEN 0 AND 47);

    IF COL_LENGTH(N'dbo.Equipment', N'PhotoData') IS NULL
        ALTER TABLE dbo.Equipment ADD PhotoData varbinary(max) NULL;

    CREATE TABLE #EquipmentRentalSeed (
        SeedOrder int IDENTITY NOT NULL,
        CategoryName nvarchar(100) COLLATE DATABASE_DEFAULT NOT NULL,
        BrandName nvarchar(100) COLLATE DATABASE_DEFAULT NOT NULL,
        ProductName nvarchar(150) COLLATE DATABASE_DEFAULT NOT NULL,
        Description nvarchar(500) COLLATE DATABASE_DEFAULT NOT NULL,
        StockQuantity int NOT NULL,
        DailyRentalPrice decimal(18, 2) NOT NULL,
        PRIMARY KEY (CategoryName, BrandName, ProductName)
    );

    INSERT #EquipmentRentalSeed (CategoryName, BrandName, ProductName, Description, StockQuantity, DailyRentalPrice)
    VALUES
        (N'TV', N'Samsung', N'Smart TV 55 inch 4K',
            N'Màn hình 55 inch, độ phân giải 4K. Có kết nối Wi-Fi và cổng HDMI để xem phim hoặc kết nối thiết bị cá nhân.', 1, 100000),
        (N'TV', N'Sony', N'Smart TV 65 inch 4K',
            N'Màn hình 65 inch, độ phân giải 4K. Phù hợp phòng khách hoặc không gian xem phim rộng.', 2, 160000),
        (N'TV', N'LG', N'Smart TV 43 inch Full HD',
            N'Màn hình 43 inch, độ phân giải Full HD. Có HDMI và điều khiển từ xa đi kèm.', 3, 80000),
        (N'Máy lạnh', N'Daikin', N'Máy lạnh Inverter 1 HP',
            N'Công suất 1 HP, có chế độ hẹn giờ và điều khiển từ xa. Dùng cho phòng nhỏ đã có vị trí lắp đặt phù hợp.', 2, 120000),
        (N'Máy lạnh', N'Panasonic', N'Máy lạnh Inverter 1.5 HP',
            N'Công suất 1.5 HP, có chế độ làm lạnh nhanh. Thiết bị cần vị trí lắp đặt cố định phù hợp.', 2, 150000),
        (N'Máy lạnh', N'LG', N'Máy lạnh di động 9.000 BTU',
            N'Máy có bánh xe và ống thoát khí nóng. Phù hợp phòng có vị trí đưa ống thoát ra ngoài.', 1, 110000),
        (N'Tủ lạnh', N'Samsung', N'Tủ lạnh ngăn đá trên 236 lít',
            N'Tủ hai cửa, tổng dung tích 236 lít. Có ngăn đông riêng để bảo quản thực phẩm cần cấp đông.', 2, 110000),
        (N'Tủ lạnh', N'Panasonic', N'Tủ lạnh 170 lít',
            N'Tủ hai cửa dung tích 170 lít. Có các kệ rời và ngăn rau củ để sắp xếp thực phẩm.', 2, 95000),
        (N'Tủ lạnh', N'Toshiba', N'Tủ lạnh mini 90 lít',
            N'Tủ một cửa dung tích 90 lít, phù hợp cất nước uống và đồ ăn nhẹ trong phòng.', 4, 65000),
        (N'Máy chiếu', N'Epson', N'Máy chiếu Full HD 3.000 lumen',
            N'Độ phân giải Full HD, độ sáng mẫu 3.000 lumen. Kèm dây nguồn và cáp HDMI.', 1, 180000),
        (N'Máy chiếu', N'BenQ', N'Máy chiếu mini HD',
            N'Máy chiếu nhỏ gọn cho phòng tối, có cổng HDMI. Màn chiếu được đặt riêng nếu cần.', 0, 120000),
        (N'Loa', N'JBL', N'Loa Bluetooth di động chống nước',
            N'Loa di động dùng pin sạc, kết nối Bluetooth với điện thoại. Có cáp sạc đi kèm.', 4, 60000),
        (N'Loa', N'Sony', N'Loa Bluetooth để bàn',
            N'Loa để bàn có nút chỉnh âm lượng trên thân và kết nối Bluetooth.', 2, 55000),
        (N'Loa', N'Bose', N'Loa soundbar cho TV',
            N'Loa thanh dùng cùng TV tương thích, có đầu vào HDMI ARC hoặc quang học. Kèm điều khiển.', 1, 95000),
        (N'Máy lọc không khí', N'Sharp', N'Máy lọc không khí phòng 30 m²',
            N'Có bộ lọc bụi và chế độ hoạt động yên tĩnh. Phù hợp phòng khoảng 30 m².', 2, 85000),
        (N'Máy lọc không khí', N'Philips', N'Máy lọc không khí có cảm biến bụi',
            N'Có đèn báo chất lượng không khí, nhiều mức quạt và chế độ tự động.', 2, 100000),
        (N'Máy lọc không khí', N'Xiaomi', N'Máy lọc không khí cỡ nhỏ',
            N'Máy lọc đặt sàn nhỏ gọn, có hiển thị chất lượng không khí và chế độ ngủ.', 3, 75000),
        (N'Máy pha cà phê', N'De''Longhi', N'Máy pha espresso bán tự động',
            N'Máy dùng cà phê xay, có vòi đánh sữa. Giá thuê tính cho máy, nguyên liệu tính riêng.', 1, 120000),
        (N'Máy pha cà phê', N'Nespresso', N'Máy pha cà phê viên nén nhỏ gọn',
            N'Máy pha một chạm, dùng viên nén tương thích. Giá thuê tính cho máy, viên nén tính riêng.', 3, 90000),
        (N'Máy pha cà phê', N'Philips', N'Máy pha cà phê lọc 1.2 lít',
            N'Máy pha nhỏ giọt có bình thủy tinh 1.2 lít. Phù hợp pha nhiều tách một lần.', 3, 65000),
        (N'Quạt', N'Panasonic', N'Quạt đứng có điều khiển',
            N'Quạt đứng chỉnh được độ cao, có nhiều mức gió, chế độ đảo hướng và hẹn giờ.', 5, 40000),
        (N'Quạt', N'Xiaomi', N'Quạt tuần hoàn để bàn',
            N'Quạt nhỏ gọn đặt trên bàn, có thể điều chỉnh hướng thổi và mức gió.', 3, 35000),
        (N'Bàn ủi', N'Philips', N'Bàn ủi hơi nước 2.000 W',
            N'Có chế độ hơi nước và núm chỉnh nhiệt theo chất liệu vải. Cần dùng với mặt phẳng chịu nhiệt.', 4, 45000),
        (N'Bàn ủi', N'Tefal', N'Bàn ủi hơi nước cầm tay',
            N'Có bình nước tháo rời, dùng làm phẳng quần áo đang treo.', 2, 55000),
        (N'Máy sấy tóc', N'Panasonic', N'Máy sấy tóc gấp gọn 1.600 W',
            N'Tay cầm gập, có chế độ gió nóng và gió mát. Phù hợp sử dụng cá nhân.', 5, 35000),
        (N'Máy sấy tóc', N'Philips', N'Máy sấy tóc 2.100 W',
            N'Có nhiều mức nhiệt và tốc độ. Kèm đầu sấy tập trung luồng gió.', 3, 45000),
        (N'Máy hút ẩm', N'Sharp', N'Máy hút ẩm 12 lít mỗi ngày',
            N'Có bình nước tháo rời và tự dừng khi bình đầy. Công suất hút ẩm danh định 12 lít/ngày.', 2, 85000),
        (N'Máy hút ẩm', N'Electrolux', N'Máy hút ẩm có hẹn giờ 20 lít',
            N'Công suất hút ẩm danh định 20 lít/ngày. Có tùy chọn hẹn giờ và ống xả liên tục.', 1, 115000),
        (N'Router Wi-Fi', N'TP-Link', N'Router Wi-Fi 6 hai băng tần',
            N'Phát Wi-Fi 2.4 GHz và 5 GHz. Cần kết nối mạng có dây từ hạ tầng sẵn có tại phòng.', 3, 55000),
        (N'Router Wi-Fi', N'ASUS', N'Router Wi-Fi mở rộng vùng phủ',
            N'Router hai băng tần có cổng mạng Ethernet, dùng mở rộng vùng phủ trong phòng có đường mạng tương thích.', 2, 70000);

    INSERT dbo.EquipmentCategory (Name)
    SELECT DISTINCT seed.CategoryName
    FROM #EquipmentRentalSeed seed
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.EquipmentCategory c WITH (UPDLOCK, HOLDLOCK) WHERE c.Name = seed.CategoryName
    );

    INSERT dbo.EquipmentBrand (Name)
    SELECT DISTINCT seed.BrandName
    FROM #EquipmentRentalSeed seed
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.EquipmentBrand b WITH (UPDLOCK, HOLDLOCK) WHERE b.Name = seed.BrandName
    );

    -- Biên dịch các câu lệnh dùng cột mới sau khi nâng cấp schema.
    EXEC sys.sp_executesql N'
        UPDATE e SET Description = seed.Description
        FROM #EquipmentRentalSeed seed
        JOIN dbo.EquipmentCategory c ON c.Name = seed.CategoryName
        JOIN dbo.EquipmentBrand b ON b.Name = seed.BrandName
        JOIN dbo.Equipment e ON e.EquipmentCategoryID = c.EquipmentCategoryID
                            AND e.EquipmentBrandID = b.EquipmentBrandID
                            AND e.Name = seed.ProductName
        WHERE NULLIF(LTRIM(RTRIM(e.Description)), N'''') IS NULL;

        INSERT dbo.Equipment (EquipmentCategoryID, EquipmentBrandID, Name, Description, StockQuantity, DailyRentalPrice)
        SELECT c.EquipmentCategoryID, b.EquipmentBrandID, seed.ProductName, seed.Description,
               seed.StockQuantity, seed.DailyRentalPrice
        FROM #EquipmentRentalSeed seed
        JOIN dbo.EquipmentCategory c ON c.Name = seed.CategoryName
        JOIN dbo.EquipmentBrand b ON b.Name = seed.BrandName
        WHERE NOT EXISTS (
            SELECT 1 FROM dbo.Equipment e WITH (UPDLOCK, HOLDLOCK)
            WHERE e.EquipmentCategoryID = c.EquipmentCategoryID
              AND e.EquipmentBrandID = b.EquipmentBrandID
              AND e.Name = seed.ProductName
        );

        UPDATE c SET PhotoSlot=photos.Slot
        FROM dbo.EquipmentCategory c
        JOIN (VALUES (N''TV'',0),(N''Máy lạnh'',1),(N''Tủ lạnh'',2),(N''Máy chiếu'',3),
                     (N''Loa'',4),(N''Máy lọc không khí'',5),(N''Máy pha cà phê'',6),(N''Quạt'',7),
                     (N''Bàn ủi'',8),(N''Máy sấy tóc'',9),(N''Máy hút ẩm'',10),(N''Router Wi-Fi'',11))
            photos(Name,Slot) ON photos.Name=c.Name
        WHERE c.PhotoSlot IS NULL;

        WITH photos AS (
            SELECT CategoryName, BrandName, ProductName,
                   ROW_NUMBER() OVER (PARTITION BY CategoryName ORDER BY SeedOrder) AS Variant
            FROM #EquipmentRentalSeed
        )
        UPDATE e SET PhotoSlot=c.PhotoSlot+12*p.Variant
        FROM photos p
        JOIN dbo.EquipmentCategory c ON c.Name=p.CategoryName
        JOIN dbo.EquipmentBrand b ON b.Name=p.BrandName
        JOIN dbo.Equipment e ON e.EquipmentCategoryID=c.EquipmentCategoryID
                            AND e.EquipmentBrandID=b.EquipmentBrandID AND e.Name=p.ProductName
        WHERE e.PhotoSlot IS NULL AND c.PhotoSlot IS NOT NULL;';

    DROP TABLE #EquipmentRentalSeed;

    DROP TABLE IF EXISTS dbo.RoomAmenityOverride, dbo.RoomTypeAmenity, dbo.Amenity;

    COMMIT TRANSACTION;
    PRINT N'Cập nhật schema và dữ liệu mẫu Trang thiết bị thành công.';
END TRY
BEGIN CATCH
    IF XACT_STATE() <> 0 ROLLBACK TRANSACTION;
    THROW;
END CATCH;
