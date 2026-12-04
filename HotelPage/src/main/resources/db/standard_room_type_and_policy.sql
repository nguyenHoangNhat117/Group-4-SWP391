-- Chạy trong database của ứng dụng sau online_room_party_pricing.sql.
-- 0 ở cả hai tùy chọn: xem trước. Bật riêng mục bạn muốn áp dụng.
SET NOCOUNT ON;
SET XACT_ABORT ON;

DECLARE @ApplyStandard bit = 0;
DECLARE @ApplyExisting bit = 0;
DECLARE @StandardPrice decimal(18,2) = 45000; -- Giá đề xuất, VND/đêm

IF OBJECT_ID(N'dbo.CK_RoomType_OnlinePartyCapacity', N'C') IS NULL
    THROW 51000, N'Cần chạy bản mới nhất của online_room_party_pricing.sql trước.', 1;

-- Điều chỉnh các giá trị gợi ý theo chính sách khách sạn trước khi áp dụng.
-- Phụ thu tính mỗi trẻ 2–11 tuổi dùng suất bổ sung mỗi đêm.
DECLARE @Policy TABLE (
    Name nvarchar(50) COLLATE DATABASE_DEFAULT PRIMARY KEY,
    MaxInfants int NOT NULL,
    ChildSurchargePerNight decimal(18,2) NOT NULL
);
INSERT @Policy (Name, MaxInfants, ChildSurchargePerNight) VALUES
    (N'Deluxe',             1,  15000),
    (N'Premier',            1,  30000),
    (N'Executive',          1,  45000),
    (N'Grand Family Suite', 2, 150000),
    (N'Presidential Suite', 2, 200000);

BEGIN TRY
    BEGIN TRANSACTION;

    IF @ApplyStandard = 1
        AND NOT EXISTS (SELECT 1 FROM dbo.RoomType WITH (UPDLOCK, HOLDLOCK) WHERE Name = N'Standard')
    BEGIN
        INSERT dbo.RoomType (Name, Description, PricePerNight, Beds, Capacity, Picture, IsActive,
                            MaxChildren, MaxInfants, ChildSurchargePerNight, MaxTotalGuests)
        VALUES (N'Standard', N'Phòng dành cho một khách, bố trí một giường đơn.',
                @StandardPrice, 1, 1, NULL, 0, 0, 0, 0, 1);
    END;

    IF @ApplyExisting = 1
    BEGIN
        UPDATE rt
        SET MaxInfants = p.MaxInfants,
            ChildSurchargePerNight = p.ChildSurchargePerNight
        FROM dbo.RoomType rt
        INNER JOIN @Policy p ON p.Name = rt.Name
        WHERE rt.MaxInfants <> p.MaxInfants
           OR rt.ChildSurchargePerNight <> p.ChildSurchargePerNight;
    END;

    COMMIT TRANSACTION;
END TRY
BEGIN CATCH
    IF @@TRANCOUNT > 0
        ROLLBACK TRANSACTION;
    THROW;
END CATCH;

-- Khi chưa có Standard, các cột bên dưới hiển thị cấu hình dự kiến.
SELECT rt.RoomTypeID, N'Standard' AS Name,
       COALESCE(rt.PricePerNight, @StandardPrice) AS PricePerNight,
       COALESCE(rt.Beds, 1) AS Beds,
       COALESCE(rt.Capacity, 1) AS Capacity,
       COALESCE(rt.MaxChildren, 0) AS ExtraChildSlots,
       COALESCE(rt.MaxInfants, 0) AS MaxInfants,
       COALESCE(rt.MaxTotalGuests, 1) AS MaxGuestsAge2Plus,
       COALESCE(rt.ChildSurchargePerNight, 0) AS ChildSurchargePerNight,
       COALESCE(rt.IsActive, CONVERT(bit, 0)) AS IsActive
FROM (VALUES (N'Standard')) AS proposed(Name)
LEFT JOIN dbo.RoomType rt ON rt.Name = proposed.Name;

SELECT rt.RoomTypeID, p.Name, rt.PricePerNight, rt.Beds, rt.Capacity,
       rt.MaxChildren AS ExtraChildSlots, rt.MaxTotalGuests AS MaxGuestsAge2Plus,
       rt.MaxInfants AS CurrentMaxInfants, p.MaxInfants AS ProposedMaxInfants,
       rt.ChildSurchargePerNight AS CurrentChildSurchargePerNight,
       p.ChildSurchargePerNight AS ProposedChildSurchargePerNight
FROM @Policy p
LEFT JOIN dbo.RoomType rt ON rt.Name = p.Name
ORDER BY rt.RoomTypeID, p.Name;
