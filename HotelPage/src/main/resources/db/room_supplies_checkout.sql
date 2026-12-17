-- Chạy trên database ứng dụng đã cập nhật main, sau room_equipment_defaults.sql và stay_damage_rates.sql.
-- Cài cấu hình đồ dùng, ảnh danh mục và số lượng mặc định. Giữ nguyên phiếu kiểm đếm và cấu hình đã có khi chạy lại.
SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.RoomEquipmentInspectionItem', 'U') IS NULL
    OR OBJECT_ID(N'dbo.StayDamageRate', 'U') IS NULL OR COL_LENGTH('dbo.RoomType','Beds') IS NULL
    THROW 51000, N'Cần cài room_equipment_defaults.sql và stay_damage_rates.sql trước.', 1;
IF COL_LENGTH('dbo.RoomType', 'MaxTotalGuests') IS NULL OR COL_LENGTH('dbo.RoomType', 'MaxChildren') IS NULL
    THROW 51000, N'Cần cập nhật giới hạn khách theo hạng phòng trước.', 1;

DECLARE @FirstInstall bit = CASE WHEN OBJECT_ID(N'dbo.RoomSupply','U') IS NULL THEN 1 ELSE 0 END;
-- Đổi thành 1 nếu muốn áp dụng lại số lượng chuẩn cho các hạng phòng đã cấu hình.
DECLARE @ResetCapacityDefaults bit = 0;

IF @FirstInstall = 1
BEGIN
    CREATE TABLE dbo.RoomSupply (
        SupplyID int IDENTITY PRIMARY KEY,
        ItemName nvarchar(250) NOT NULL UNIQUE CHECK (LEN(ItemName)>0),
        PerBed bit NOT NULL,
        DefaultQty int NOT NULL CHECK (DefaultQty BETWEEN 1 AND 1000),
        -- 0 = miễn phí
        UnitPrice decimal(12,0) NOT NULL CHECK (UnitPrice BETWEEN 0 AND 1000000000),
        Active bit NOT NULL DEFAULT 1,
        LegacyRateID int NULL REFERENCES dbo.StayDamageRate(RateID),
        Revision rowversion
    );

    -- Giữ bảng giá cũ làm tham chiếu lịch sử. Ưu tiên giá và trạng thái đã có.
    INSERT dbo.RoomSupply(ItemName,PerBed,DefaultQty,UnitPrice,Active,LegacyRateID)
    SELECT ItemName,0,2,UnitPrice,Active,RateID FROM dbo.StayDamageRate;

    DECLARE @defaults TABLE(ItemName nvarchar(250),PerBed bit,Qty int,Price int);
    INSERT @defaults VALUES
        (N'Nước suối La Vie 500 ml',0,2,0),
        (N'Cà phê ống',0,4,0),
        (N'Mì ly',0,2,0),
        (N'Bộ bàn chải và kem đánh răng dùng một lần',0,2,0),
        (N'Bộ cạo râu dùng một lần',0,1,0),
        (N'Gối nằm',1,2,150000),
        (N'Gối ôm',1,1,180000),
        (N'Ga giường',1,1,250000),
        (N'Mền (chăn)',1,1,350000),
        (N'Ly thủy tinh',0,2,50000),
        (N'Cốc sứ',0,2,70000),
        (N'Khăn lau mặt',0,2,40000),
        (N'Khăn tắm',0,2,80000),
        (N'Dép phòng tái sử dụng (đôi)',0,2,60000),
        (N'Gương nhỏ trong phòng',0,1,250000);

    UPDATE s SET PerBed=d.PerBed,DefaultQty=d.Qty
    FROM dbo.RoomSupply s JOIN @defaults d ON s.ItemName=d.ItemName;
    INSERT dbo.RoomSupply(ItemName,PerBed,DefaultQty,UnitPrice)
    SELECT ItemName,PerBed,Qty,Price FROM @defaults d
    WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomSupply s WHERE s.ItemName=d.ItemName);

    CREATE TABLE dbo.RoomTypeSupply (
        RoomTypeID int NOT NULL REFERENCES dbo.RoomType(RoomTypeID) ON DELETE CASCADE,
        SupplyID int NOT NULL REFERENCES dbo.RoomSupply(SupplyID),
        Quantity int NOT NULL CHECK (Quantity BETWEEN 1 AND 1000),
        PRIMARY KEY(RoomTypeID,SupplyID)
    );
    INSERT dbo.RoomTypeSupply(RoomTypeID,SupplyID,Quantity)
    SELECT t.RoomTypeID,s.SupplyID,s.DefaultQty * CASE WHEN s.PerBed=1 THEN COALESCE(NULLIF(t.Beds,0),1) ELSE 1 END
    FROM dbo.RoomType t CROSS JOIN dbo.RoomSupply s
    JOIN @defaults d ON d.ItemName=s.ItemName WHERE s.Active=1;

    CREATE TABLE dbo.RoomSupplyInspectionItem (
        BookingDetailID int NOT NULL REFERENCES dbo.RoomEquipmentInspection(BookingDetailID),
        SupplyID int NOT NULL REFERENCES dbo.RoomSupply(SupplyID),
        ItemName nvarchar(250) NOT NULL,
        PerBed bit NOT NULL,
        UnitPrice decimal(12,0) NOT NULL CHECK (UnitPrice BETWEEN 0 AND 1000000000),
        Quantity int NOT NULL CHECK (Quantity BETWEEN 1 AND 1000),
        RemainingQty int NULL,
        ChargeID int NULL REFERENCES dbo.StayCharge(ChargeID),
        PRIMARY KEY(BookingDetailID,SupplyID),
        CHECK (RemainingQty IS NULL OR RemainingQty BETWEEN 0 AND Quantity),
        CHECK (CASE WHEN UnitPrice>0 AND RemainingQty<Quantity THEN 1 ELSE 0 END =
               CASE WHEN ChargeID IS NULL THEN 0 ELSE 1 END)
    );
    CREATE UNIQUE INDEX UX_SupplyCharge ON dbo.RoomSupplyInspectionItem(ChargeID) WHERE ChargeID IS NOT NULL;
END;

IF COL_LENGTH('dbo.RoomSupply', 'CatalogPhoto') IS NULL
    ALTER TABLE dbo.RoomSupply ADD CatalogPhoto varbinary(max) NULL;
IF COL_LENGTH('dbo.RoomSupply', 'CatalogImageKey') IS NULL
    ALTER TABLE dbo.RoomSupply ADD CatalogImageKey varchar(40) NULL;

EXEC sys.sp_executesql N'
    UPDATE s SET CatalogImageKey = seed.ImageKey
    FROM dbo.RoomSupply s
    JOIN (VALUES
        (N''Nước suối La Vie 500 ml'', ''water''),
        (N''Cà phê ống'', ''coffee''),
        (N''Mì ly'', ''noodles''),
        (N''Bộ bàn chải và kem đánh răng dùng một lần'', ''dental''),
        (N''Bộ cạo râu dùng một lần'', ''razor''),
        (N''Gối nằm'', ''pillow''),
        (N''Gối ôm'', ''bolster''),
        (N''Ga giường'', ''sheet''),
        (N''Mền (chăn)'', ''blanket''),
        (N''Ly thủy tinh'', ''glass''),
        (N''Cốc sứ'', ''mug''),
        (N''Khăn lau mặt'', ''face-towel''),
        (N''Khăn tắm'', ''bath-towel''),
        (N''Dép phòng tái sử dụng (đôi)'', ''slippers''),
        (N''Gương nhỏ trong phòng'', ''mirror'')
    ) seed(ItemName, ImageKey) ON s.ItemName = seed.ItemName
    WHERE s.CatalogImageKey IS NULL AND s.CatalogPhoto IS NULL;
';

IF @FirstInstall = 1 OR @ResetCapacityDefaults = 1
EXEC sys.sp_executesql N'
    DECLARE @Defaults TABLE (
        RoomTypeID int NOT NULL,
        SupplyID int NOT NULL,
        Quantity int NOT NULL CHECK (Quantity BETWEEN 1 AND 1000),
        PRIMARY KEY (RoomTypeID, SupplyID)
    );

    INSERT @Defaults (RoomTypeID, SupplyID, Quantity)
    SELECT t.RoomTypeID, s.SupplyID, preset.Quantity
    FROM dbo.RoomType t WITH (UPDLOCK, HOLDLOCK)
    CROSS APPLY (VALUES (
        CASE WHEN t.Capacity + t.MaxChildren < t.MaxTotalGuests THEN t.Capacity + t.MaxChildren ELSE t.MaxTotalGuests END,
        CASE WHEN t.Capacity < t.MaxTotalGuests THEN t.Capacity ELSE t.MaxTotalGuests END
    )) AS capacity(Guests, Adults)
    CROSS APPLY (VALUES
        (''water'', capacity.Guests),
        (''coffee'', 2 * capacity.Adults),
        (''noodles'', capacity.Guests),
        (''dental'', capacity.Guests),
        (''razor'', (capacity.Adults + 1) / 2),
        (''pillow'', CASE WHEN 2 * t.Beds > capacity.Guests THEN 2 * t.Beds ELSE capacity.Guests END),
        (''bolster'', t.Beds),
        (''sheet'', t.Beds),
        (''blanket'', t.Beds),
        (''glass'', capacity.Guests),
        (''mug'', capacity.Guests),
        (''face-towel'', capacity.Guests),
        (''bath-towel'', capacity.Guests),
        (''slippers'', capacity.Guests),
        (''mirror'', 1)
    ) AS preset(ImageKey, Quantity)
    JOIN dbo.RoomSupply s WITH (HOLDLOCK) ON s.CatalogImageKey = preset.ImageKey AND s.Active = 1
    WHERE t.Name IN (N''Standard'', N''Deluxe'', N''Premier'', N''Executive'', N''Grand Family Suite'', N''Presidential Suite'', N''President Suite'');

    UPDATE configured SET Quantity = preset.Quantity
    FROM dbo.RoomTypeSupply configured
    JOIN @Defaults preset ON preset.RoomTypeID = configured.RoomTypeID AND preset.SupplyID = configured.SupplyID
    WHERE configured.Quantity <> preset.Quantity;

    INSERT dbo.RoomTypeSupply (RoomTypeID, SupplyID, Quantity)
    SELECT preset.RoomTypeID, preset.SupplyID, preset.Quantity
    FROM @Defaults preset
    WHERE NOT EXISTS (
        SELECT 1 FROM dbo.RoomTypeSupply configured WITH (UPDLOCK, HOLDLOCK)
        WHERE configured.RoomTypeID = preset.RoomTypeID AND configured.SupplyID = preset.SupplyID
    );
';

COMMIT;

GO

-- Dữ liệu mẫu cho Staff, chỉ bật trên database phát triển bằng cách đổi 0 thành 1.
-- Có thể chạy riêng từ đây nếu đã áp dụng cấu hình số lượng ở trên.
DECLARE @SeedStaffDemo bit = 0;
IF @SeedStaffDemo = 0 RETURN;

SET ANSI_NULLS ON;
SET QUOTED_IDENTIFIER ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF COL_LENGTH('dbo.RoomSupply', 'CatalogImageKey') IS NULL OR OBJECT_ID(N'dbo.RoomDepartureLog', N'U') IS NULL
    THROW 51000, N'Cần chạy phần cài đồ dùng ở trên và room_departure.sql trước.', 1;

DECLARE @LockResult int;
EXEC @LockResult = sys.sp_getapplock @Resource = N'RoomSuppliesStaffDemo', @LockMode = 'Exclusive',
    @LockOwner = 'Transaction', @LockTimeout = 5000;
IF @LockResult < 0
    THROW 51000, N'Đang tạo dữ liệu mẫu phụ phí. Thử lại sau.', 1;

DECLARE @Email nvarchar(100) = N'room-supplies-demo@example.invalid';
DECLARE @TypeName nvarchar(100) = N'Mẫu kiểm tra phụ phí';
DECLARE @Phone nvarchar(20) = N'0900000000';
DECLARE @Price decimal(18,2) = 800000;
DECLARE @DemoTypeID int, @SourceTypeID int, @CustomerID int;

SELECT @DemoTypeID = RoomTypeID FROM dbo.RoomType WHERE Name = @TypeName AND IsActive = 0;
IF EXISTS (SELECT 1 FROM dbo.RoomType WHERE Name = @TypeName AND IsActive = 1)
    THROW 51000, N'Hạng phòng mẫu đang mở bán. Kiểm tra lại trước khi tạo đơn mẫu.', 1;

IF @DemoTypeID IS NULL
BEGIN
    SELECT TOP (1) @SourceTypeID = t.RoomTypeID
    FROM dbo.RoomType t
    WHERE t.IsActive = 1
        AND EXISTS (
            SELECT 1 FROM dbo.RoomTypeSupply c JOIN dbo.RoomSupply s ON s.SupplyID = c.SupplyID
            WHERE c.RoomTypeID = t.RoomTypeID AND s.Active = 1 AND s.UnitPrice = 0
        )
        AND EXISTS (
            SELECT 1 FROM dbo.RoomTypeSupply c JOIN dbo.RoomSupply s ON s.SupplyID = c.SupplyID
            WHERE c.RoomTypeID = t.RoomTypeID AND s.Active = 1 AND s.UnitPrice > 0
        )
        AND EXISTS (
            SELECT 1 FROM dbo.RoomTypeEquipment c JOIN dbo.Equipment e ON e.EquipmentID = c.EquipmentID
            WHERE c.RoomTypeID = t.RoomTypeID AND e.MaxCompensation > 0
        )
    ORDER BY CASE WHEN t.Name = N'Deluxe' THEN 0 ELSE 1 END, t.RoomTypeID;
    IF @SourceTypeID IS NULL
        THROW 51000, N'Cần có một hạng phòng cấu hình đồ dùng miễn phí, đồ dùng tính phí và thiết bị có mức bồi thường.', 1;

    INSERT dbo.RoomType (Name, PricePerNight, Beds, Capacity, IsActive, MaxChildren, MaxInfants, ChildSurchargePerNight, MaxTotalGuests)
    SELECT @TypeName, @Price, Beds, Capacity, 0, MaxChildren, MaxInfants, ChildSurchargePerNight, MaxTotalGuests
    FROM dbo.RoomType WHERE RoomTypeID = @SourceTypeID;
    SET @DemoTypeID = CONVERT(int, SCOPE_IDENTITY());

    INSERT dbo.RoomTypeSupply (RoomTypeID, SupplyID, Quantity)
    SELECT @DemoTypeID, c.SupplyID, c.Quantity
    FROM dbo.RoomTypeSupply c JOIN dbo.RoomSupply s ON s.SupplyID = c.SupplyID
    WHERE c.RoomTypeID = @SourceTypeID AND s.Active = 1;

    INSERT dbo.RoomTypeEquipment (RoomTypeID, EquipmentID, Quantity)
    SELECT @DemoTypeID, EquipmentID, Quantity FROM dbo.RoomTypeEquipment WHERE RoomTypeID = @SourceTypeID;
END;

SELECT @CustomerID = CustomerID FROM dbo.Customer WHERE Email = @Email AND UserID IS NULL;
IF @CustomerID IS NULL
BEGIN
    INSERT dbo.Customer (FirstName, LastName, Email, Phone) VALUES (N'Mẫu', N'Kiểm tra phụ phí', @Email, @Phone);
    SET @CustomerID = CONVERT(int, SCOPE_IDENTITY());
END;

DECLARE @Now datetime2(0) = SYSUTCDATETIME();
DECLARE @Today date = CONVERT(date, DATEADD(hour, 7, @Now));
DECLARE @NormalDue date = DATEADD(day, 1, @Today);
DECLARE @LateDue date = DATEADD(day, -1, @Today);
DECLARE @Cases TABLE (CaseID int PRIMARY KEY, ContactName nvarchar(150) UNIQUE, DueDate date, BookingID int, RoomNumber int);
INSERT @Cases (CaseID, ContactName, DueDate) VALUES
    (1, N'Mẫu phụ phí - Đồ dùng phòng', @NormalDue),
    (2, N'Mẫu phụ phí - Thiết bị hư hoặc mất', @NormalDue),
    (3, N'Mẫu phụ phí - Bàn giao quá hạn', @LateDue);

UPDATE c SET BookingID = b.BookingID, RoomNumber = COALESCE(d.RoomNumber, d.AssignedRoomNumber)
FROM @Cases c
JOIN dbo.Booking b ON b.ContactName = c.ContactName AND b.CustomerID = @CustomerID AND b.ContactEmail = @Email
JOIN dbo.BookingDetail d ON d.BookingID = b.BookingID;

;WITH OpenSlots AS (
    SELECT f.FloorNumber * 100 + n.Position AS RoomNumber, f.MaxRooms - occupied.Rooms AS Remaining,
        ROW_NUMBER() OVER (PARTITION BY f.FloorNumber ORDER BY n.Position) AS FloorSlot
    FROM dbo.RoomFloor f WITH (UPDLOCK, HOLDLOCK)
    CROSS JOIN (VALUES (1),(2),(3),(4),(5),(6),(7),(8),(9),(10)) n(Position)
    CROSS APPLY (
        SELECT COUNT(*) Rooms FROM dbo.Room r WITH (UPDLOCK, HOLDLOCK) WHERE r.FloorNumber = f.FloorNumber
    ) occupied
    WHERE f.IsActive = 1 AND f.FloorNumber BETWEEN 1 AND 6 AND f.RequiredRoomTypeID IS NULL
        AND NOT EXISTS (
            SELECT 1 FROM dbo.Room r WITH (UPDLOCK, HOLDLOCK) WHERE r.RoomNumber = f.FloorNumber * 100 + n.Position
        )
), NumberedSlots AS (
    SELECT RoomNumber, ROW_NUMBER() OVER (ORDER BY RoomNumber) AS Slot FROM OpenSlots WHERE FloorSlot <= Remaining
), MissingCases AS (
    SELECT CaseID, ROW_NUMBER() OVER (ORDER BY CaseID) AS Slot FROM @Cases WHERE BookingID IS NULL
)
UPDATE c SET RoomNumber = s.RoomNumber
FROM @Cases c JOIN MissingCases m ON m.CaseID = c.CaseID JOIN NumberedSlots s ON s.Slot = m.Slot;

IF EXISTS (SELECT 1 FROM @Cases WHERE BookingID IS NULL AND RoomNumber IS NULL)
    THROW 51000, N'Mặt bằng thử nghiệm không đủ vị trí trống để tạo ba phòng mẫu.', 1;

INSERT dbo.Room (RoomNumber, RoomTypeID, FloorNumber)
SELECT c.RoomNumber, @DemoTypeID, c.RoomNumber / 100 FROM @Cases c WHERE c.BookingID IS NULL;

DECLARE @NewBookings TABLE (BookingID int PRIMARY KEY, ContactName nvarchar(150), StartedAt datetime2(0));
INSERT dbo.Booking (CustomerID, Status, TotalPrice, ContactName, ContactPhone, ContactEmail,
    OnlineDepositPolicy, OnlinePaymentPercent, Adults, Children, Infants, ActualGuestCount, ActualCheckInAt, BookingConsentAt)
OUTPUT inserted.BookingID, inserted.ContactName, inserted.ActualCheckInAt INTO @NewBookings
SELECT @CustomerID, 'checked_in', @Price, c.ContactName, @Phone, @Email,
    1, 100, 1, 0, 0, 1, DATEADD(hour, -7, CONVERT(datetime2(0), DATEADD(day, -1, c.DueDate))), @Now
FROM @Cases c WHERE c.BookingID IS NULL;

DECLARE @NewRooms TABLE (BookingDetailID int PRIMARY KEY);
INSERT dbo.BookingDetail (BookingID, RoomNumber, AssignedRoomNumber, RoomTypeID, BookedRoomTypeName,
    CheckInDate, CheckOutDate, PricePerNight, GuestCount, BookedAdults, BookedChildren, BookedInfants,
    ChargedChildren, ChildSurchargePerNight, ActualGuestCount, ActualAdults, ActualChildren, ActualInfants, StayStartedAt)
OUTPUT inserted.BookingDetailID INTO @NewRooms
SELECT b.BookingID, c.RoomNumber, c.RoomNumber, @DemoTypeID, @TypeName,
    DATEADD(day, -1, c.DueDate), c.DueDate, @Price, 1, 1, 0, 0, 0, 0, 1, 1, 0, 0, b.StartedAt
FROM @NewBookings b JOIN @Cases c ON c.ContactName = b.ContactName;

INSERT dbo.Payment (BookingID, Amount, PaymentMethod, PaymentStatus, PaymentDate, TransactionCode)
SELECT BookingID, @Price, 'e_wallet', 'paid', StartedAt, CONCAT('ROOM-SUPPLY-QA-', BookingID) FROM @NewBookings;

INSERT dbo.RoomEquipmentInspection (BookingDetailID, CapturedAt)
SELECT n.BookingDetailID, d.StayStartedAt FROM @NewRooms n JOIN dbo.BookingDetail d ON d.BookingDetailID = n.BookingDetailID;

INSERT dbo.RoomEquipmentInspectionItem (BookingDetailID, EquipmentID, EquipmentName, Quantity)
SELECT n.BookingDetailID, c.EquipmentID, e.Name, c.Quantity
FROM @NewRooms n CROSS JOIN dbo.RoomTypeEquipment c JOIN dbo.Equipment e ON e.EquipmentID = c.EquipmentID
WHERE c.RoomTypeID = @DemoTypeID;

INSERT dbo.RoomSupplyInspectionItem (BookingDetailID, SupplyID, ItemName, PerBed, UnitPrice, Quantity)
SELECT n.BookingDetailID, c.SupplyID, s.ItemName, s.PerBed, s.UnitPrice, c.Quantity
FROM @NewRooms n CROSS JOIN dbo.RoomTypeSupply c JOIN dbo.RoomSupply s ON s.SupplyID = c.SupplyID
WHERE c.RoomTypeID = @DemoTypeID AND s.Active = 1;

COMMIT;

SELECT b.BookingID, COALESCE(d.RoomNumber, d.AssignedRoomNumber) AS RoomNumber, b.ContactName, d.CheckOutDate, b.Status
FROM @Cases c JOIN dbo.Booking b ON b.ContactName = c.ContactName
JOIN dbo.BookingDetail d ON d.BookingID = b.BookingID
WHERE b.CustomerID = @CustomerID AND b.ContactEmail = @Email ORDER BY c.CaseID;
