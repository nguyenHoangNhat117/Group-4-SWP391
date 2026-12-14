-- Chạy trên HotelDB local sau room_equipment_defaults.sql. Các giá bên dưới là giá mẫu.
-- Giữ mọi giá và cấu hình hạng phòng đã nhập. Các đơn DEMO được gắn nhãn riêng.
SET NOCOUNT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
SET XACT_ABORT ON;

IF OBJECT_ID(N'dbo.RoomEquipmentInspectionItem', N'U') IS NULL
    THROW 51040, N'Cần chạy room_equipment_defaults.sql trước khi thêm dữ liệu mẫu.', 1;

BEGIN TRANSACTION;

DECLARE @Prices TABLE (Name nvarchar(150) PRIMARY KEY, Cap decimal(12,0));
INSERT @Prices VALUES
(N'Bàn ủi hơi nước 2.000 W', 900000), (N'Bàn ủi hơi nước cầm tay', 750000),
(N'Loa soundbar cho TV', 2400000), (N'Loa Bluetooth di động chống nước', 1100000), (N'Loa Bluetooth để bàn', 900000),
(N'Máy chiếu mini HD', 3500000), (N'Máy chiếu Full HD 3.000 lumen', 10500000),
(N'Máy hút ẩm có hẹn giờ 20 lít', 5300000), (N'Máy hút ẩm 12 lít mỗi ngày', 4000000),
(N'Máy lạnh Inverter 1 HP', 9000000), (N'Máy lạnh di động 9.000 BTU', 8500000), (N'Máy lạnh Inverter 1.5 HP', 12500000),
(N'Máy lọc không khí có cảm biến bụi', 4700000), (N'Máy lọc không khí phòng 30 m²', 3300000), (N'Máy lọc không khí cỡ nhỏ', 1900000),
(N'Máy pha espresso bán tự động', 5300000), (N'Máy pha cà phê viên nén nhỏ gọn', 2900000), (N'Máy pha cà phê lọc 1.2 lít', 950000),
(N'Máy sấy tóc gấp gọn 1.600 W', 600000), (N'Máy sấy tóc 2.100 W', 850000),
(N'Quạt đứng có điều khiển', 950000), (N'Quạt tuần hoàn để bàn', 750000),
(N'Router Wi-Fi mở rộng vùng phủ', 1200000), (N'Router Wi-Fi 6 hai băng tần', 1800000),
(N'Tủ lạnh 170 lít', 4200000), (N'Tủ lạnh ngăn đá trên 236 lít', 6500000), (N'Tủ lạnh mini 90 lít', 2900000),
(N'Smart TV 43 inch Full HD', 5600000), (N'Smart TV 55 inch 4K', 9800000), (N'Smart TV 65 inch 4K', 14500000);

UPDATE e SET MaxCompensation=p.Cap
FROM dbo.Equipment e JOIN @Prices p ON p.Name=e.Name
WHERE e.MaxCompensation IS NULL;

DECLARE @Presets TABLE (RoomName nvarchar(100), DeviceName nvarchar(150), Quantity int);
INSERT @Presets VALUES
(N'Standard',N'Máy sấy tóc gấp gọn 1.600 W',1), (N'Standard',N'Smart TV 43 inch Full HD',1),
(N'Standard',N'Tủ lạnh mini 90 lít',1), (N'Standard',N'Máy lạnh Inverter 1 HP',1),
(N'Deluxe',N'Máy sấy tóc 2.100 W',1), (N'Deluxe',N'Smart TV 43 inch Full HD',1),
(N'Deluxe',N'Tủ lạnh mini 90 lít',1), (N'Deluxe',N'Máy lạnh Inverter 1 HP',1), (N'Deluxe',N'Bàn ủi hơi nước 2.000 W',1),
(N'Premier',N'Máy sấy tóc 2.100 W',1), (N'Premier',N'Smart TV 55 inch 4K',1), (N'Premier',N'Tủ lạnh 170 lít',1),
(N'Premier',N'Máy lạnh Inverter 1.5 HP',1), (N'Premier',N'Máy pha cà phê lọc 1.2 lít',1),
(N'Executive',N'Máy sấy tóc 2.100 W',1), (N'Executive',N'Smart TV 55 inch 4K',1), (N'Executive',N'Tủ lạnh 170 lít',1),
(N'Executive',N'Máy lạnh Inverter 1.5 HP',1), (N'Executive',N'Máy pha cà phê viên nén nhỏ gọn',1),
(N'Executive',N'Máy lọc không khí phòng 30 m²',1),
(N'Grand Family Suite',N'Máy sấy tóc gấp gọn 1.600 W',2), (N'Grand Family Suite',N'Smart TV 55 inch 4K',2),
(N'Grand Family Suite',N'Tủ lạnh ngăn đá trên 236 lít',1), (N'Grand Family Suite',N'Máy lạnh Inverter 1.5 HP',2),
(N'Grand Family Suite',N'Máy pha cà phê lọc 1.2 lít',1), (N'Grand Family Suite',N'Bàn ủi hơi nước 2.000 W',1),
(N'Presidential Suite',N'Máy sấy tóc 2.100 W',2), (N'Presidential Suite',N'Smart TV 65 inch 4K',2),
(N'Presidential Suite',N'Tủ lạnh ngăn đá trên 236 lít',1), (N'Presidential Suite',N'Máy lạnh Inverter 1.5 HP',2),
(N'Presidential Suite',N'Máy pha espresso bán tự động',1), (N'Presidential Suite',N'Loa soundbar cho TV',1),
(N'Presidential Suite',N'Máy lọc không khí có cảm biến bụi',1);

INSERT dbo.RoomTypeEquipment (RoomTypeID,EquipmentID,Quantity)
SELECT rt.RoomTypeID,e.EquipmentID,p.Quantity
FROM @Presets p JOIN dbo.RoomType rt ON rt.Name=p.RoomName
CROSS APPLY (SELECT TOP (1) v.EquipmentID FROM dbo.Equipment v
             WHERE v.Name=p.DeviceName AND v.MaxCompensation IS NOT NULL ORDER BY v.EquipmentID) e
WHERE NOT EXISTS (SELECT 1 FROM dbo.RoomTypeEquipment used WHERE used.RoomTypeID=rt.RoomTypeID);

DECLARE @Today date=CONVERT(date,DATEADD(hour,7,SYSUTCDATETIME()));
DECLARE @Staff int=(SELECT MIN(UserID) FROM dbo.[User] WHERE Role='staff' AND AccountStatus='active');
DECLARE @Cases TABLE (Id int PRIMARY KEY, Marker nvarchar(140), State varchar(20), Rooms int);
INSERT @Cases VALUES
(1,N'DEMO TTB 01 · Khách chờ nhận phòng','confirmed',1),
(2,N'DEMO TTB 02 · Hai phòng chờ kiểm tra thiết bị','checked_in',2),
(3,N'DEMO TTB 03 · Hư một phần chờ Admin duyệt','checked_out',1);

IF @Staff IS NOT NULL AND EXISTS (SELECT 1 FROM @Cases c WHERE NOT EXISTS
    (SELECT 1 FROM dbo.Booking b WHERE b.SpecialRequest=c.Marker))
BEGIN
    DECLARE @Customer int=(SELECT MIN(CustomerID) FROM dbo.Customer WHERE Email=N'swp391-thietbi@example.test');
    IF @Customer IS NULL
    BEGIN
        INSERT dbo.Customer(FirstName,LastName,Email,Phone,Country)
        VALUES(N'DEMO',N'Trang thiết bị',N'swp391-thietbi@example.test',N'0900000001',N'Việt Nam');
        SET @Customer=SCOPE_IDENTITY();
    END;

    DECLARE @Available TABLE (RoomNumber int PRIMARY KEY, RoomTypeID int);
    INSERT @Available
    SELECT r.RoomNumber,r.RoomTypeID FROM dbo.Room r WITH (UPDLOCK,HOLDLOCK)
    JOIN dbo.RoomType t ON t.RoomTypeID=r.RoomTypeID AND t.IsActive=1
    WHERE r.Status='available' AND r.NeedsCleaning=0
        AND EXISTS (SELECT 1 FROM dbo.RoomTypeEquipment f WHERE f.RoomTypeID=r.RoomTypeID)
        AND NOT EXISTS (SELECT 1 FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID
            WHERE d.RoomNumber=r.RoomNumber AND b.Status IN ('pending','confirmed','checked_in')
                AND d.StayEndedAt IS NULL AND d.MissedAt IS NULL
                AND d.CheckInDate<DATEADD(day,1,@Today) AND d.CheckOutDate>=@Today)
        AND NOT EXISTS (SELECT 1 FROM dbo.RoomMaintenance m WHERE m.RoomNumber=r.RoomNumber
            AND m.CancelledAt IS NULL AND m.EndedAt IS NULL
            AND m.StartsOn<DATEADD(day,1,@Today) AND m.ReopensOn>@Today);

    DECLARE @Selected TABLE (RoomNumber int PRIMARY KEY);
    DECLARE @Details TABLE (BookingDetailID int PRIMARY KEY);
    DECLARE @Case int=1, @Marker nvarchar(140), @State varchar(20), @Rooms int, @Type int, @Booking int;
    DECLARE @Name nvarchar(150), @Nightly decimal(18,2), @From date, @To date, @Started datetime2(7), @Ended datetime2(7);

    WHILE @Case<=3
    BEGIN
        SELECT @Marker=Marker,@State=State,@Rooms=Rooms FROM @Cases WHERE Id=@Case;
        IF NOT EXISTS (SELECT 1 FROM dbo.Booking WHERE SpecialRequest=@Marker)
        BEGIN
            SET @Type=NULL;
            SELECT TOP (1) @Type=a.RoomTypeID FROM @Available a JOIN dbo.RoomType t ON t.RoomTypeID=a.RoomTypeID
            GROUP BY a.RoomTypeID,t.Name HAVING COUNT(*)>=@Rooms
            ORDER BY CASE t.Name WHEN N'Standard' THEN 0 WHEN N'Premier' THEN 1 WHEN N'Deluxe' THEN 2 ELSE 3 END,a.RoomTypeID;
            IF @Type IS NOT NULL
            BEGIN
                DELETE FROM @Selected;
                DELETE FROM @Details;
                INSERT @Selected SELECT TOP (@Rooms) RoomNumber FROM @Available WHERE RoomTypeID=@Type ORDER BY RoomNumber DESC;
                DELETE a FROM @Available a JOIN @Selected s ON s.RoomNumber=a.RoomNumber;
                SELECT @Name=Name,@Nightly=PricePerNight FROM dbo.RoomType WHERE RoomTypeID=@Type;
                SET @From=CASE WHEN @Case=3 THEN DATEADD(day,-1,@Today) ELSE @Today END;
                SET @To=DATEADD(day,1,@From);
                SET @Started=CASE WHEN @Case=2 THEN DATEADD(minute,-20,SYSUTCDATETIME())
                                  WHEN @Case=3 THEN DATEADD(day,-1,SYSUTCDATETIME()) END;
                SET @Ended=CASE WHEN @Case=3 THEN SYSUTCDATETIME() END;

                INSERT dbo.Booking(CustomerID,Status,TotalPrice,SpecialRequest,ContactName,ContactPhone,ContactEmail,
                    OnlineDepositPolicy,Adults,Children,Infants,OnlinePaymentPercent,BookingConsentAt,ActualCheckInAt,
                    ActualCheckOutAt,IdentityVerifiedBy,ActualGuestCount)
                VALUES(@Customer,@State,@Nightly*@Rooms,@Marker,@Marker,N'0900000001',N'swp391-thietbi@example.test',
                    1,@Rooms,0,0,100,SYSUTCDATETIME(),@Started,@Ended,
                    CASE WHEN @Started IS NOT NULL THEN @Staff END,CASE WHEN @Started IS NOT NULL THEN @Rooms END);
                SET @Booking=SCOPE_IDENTITY();

                INSERT dbo.BookingDetail(BookingID,RoomNumber,CheckInDate,CheckOutDate,PricePerNight,GuestCount,RoomTypeID,BookedAdults,
                    BookedChildren,BookedInfants,ChargedChildren,ChildSurchargePerNight,IsProvisionalRoom,BookedRoomTypeName,
                    AssignedRoomNumber,StayStartedAt,HandedBackAt,StayEndedAt,ActualGuestCount,ActualAdults,ActualChildren,ActualInfants)
                OUTPUT inserted.BookingDetailID INTO @Details
                SELECT @Booking,RoomNumber,@From,@To,@Nightly,1,@Type,1,0,0,0,0,CASE WHEN @Case=1 THEN 1 ELSE 0 END,@Name,
                    CASE WHEN @Started IS NOT NULL THEN RoomNumber END,@Started,@Ended,@Ended,
                    CASE WHEN @Started IS NOT NULL THEN 1 END,CASE WHEN @Started IS NOT NULL THEN 1 END,
                    CASE WHEN @Started IS NOT NULL THEN 0 END,CASE WHEN @Started IS NOT NULL THEN 0 END
                FROM @Selected;

                INSERT dbo.Payment(BookingID,Amount,PaymentMethod,PaymentStatus,PaymentDate,TransactionCode)
                VALUES(@Booking,@Nightly*@Rooms,'cash','paid',SYSDATETIME(),CONCAT('DEMO-TTB-',@Booking));

                IF @Case IN (2,3)
                BEGIN
                    INSERT dbo.RoomEquipmentInspection(BookingDetailID,CapturedAt,CheckedAt,CheckedBy)
                    SELECT BookingDetailID,@Started,@Ended,CASE WHEN @Case=3 THEN @Staff END FROM @Details;
                    INSERT dbo.RoomEquipmentInspectionItem(BookingDetailID,EquipmentID,EquipmentName,Quantity,
                        Condition,AffectedQuantity,ProposedUnitPrice,MaxCompensation)
                    SELECT d.BookingDetailID,e.EquipmentID,e.Name,t.Quantity,
                        CASE WHEN @Case=3 THEN 'ok' END,CASE WHEN @Case=3 THEN 0 END,
                        CASE WHEN @Case=3 THEN 0 END,CASE WHEN @Case=3 THEN e.MaxCompensation END
                    FROM @Details d CROSS JOIN dbo.RoomTypeEquipment t
                    JOIN dbo.Equipment e ON e.EquipmentID=t.EquipmentID WHERE t.RoomTypeID=@Type;
                END;
                IF @Case=3
                BEGIN
                    DECLARE @Detail int=(SELECT MIN(BookingDetailID) FROM @Details);
                    DECLARE @Device int, @DeviceName nvarchar(150), @Cap decimal(12,0), @Proposal decimal(12,0);
                    SELECT TOP (1) @Device=EquipmentID,@DeviceName=EquipmentName,@Cap=MaxCompensation
                    FROM dbo.RoomEquipmentInspectionItem WHERE BookingDetailID=@Detail
                    ORDER BY CASE WHEN EquipmentName LIKE N'Máy sấy%' THEN 0 ELSE 1 END,EquipmentID;
                    SET @Proposal=CASE WHEN @Cap>=150000 THEN 150000 ELSE @Cap END;
                    INSERT dbo.StayCharge(BookingID,BookingDetailID,EquipmentID,Kind,Status,Title,Note,Quantity,UnitPrice,Amount,CreatedBy,RequestKey)
                    VALUES(@Booking,@Detail,@Device,'damage','pending',@DeviceName,N'DEMO: hư một phần, có báo giá sửa.',1,@Proposal,0,@Staff,NEWID());
                    UPDATE dbo.RoomEquipmentInspectionItem SET Condition='partial',AffectedQuantity=1,
                        ProposedUnitPrice=@Proposal,Note=N'DEMO: hư một phần, có báo giá sửa.',ChargeID=SCOPE_IDENTITY()
                    WHERE BookingDetailID=@Detail AND EquipmentID=@Device;
                END;
            END
            ELSE PRINT N'Bỏ qua một đơn DEMO vì không có đủ phòng sẵn sàng.';
        END;
        SET @Case+=1;
    END;
END
ELSE IF @Staff IS NULL PRINT N'Đã chuẩn bị thiết bị. Cần tài khoản Staff hoạt động để thêm đơn DEMO.';

COMMIT;

SELECT COUNT(*) AS DevicesWithCompensation FROM dbo.Equipment WHERE MaxCompensation IS NOT NULL;
SELECT t.Name,COUNT(f.EquipmentID) AS DeviceTypes FROM dbo.RoomType t
LEFT JOIN dbo.RoomTypeEquipment f ON f.RoomTypeID=t.RoomTypeID WHERE t.IsActive=1 GROUP BY t.Name ORDER BY t.Name;
SELECT b.BookingID,b.Status,b.SpecialRequest,d.RoomNumber FROM dbo.Booking b JOIN @Cases c ON c.Marker=b.SpecialRequest
JOIN dbo.BookingDetail d ON d.BookingID=b.BookingID ORDER BY c.Id,d.RoomNumber;