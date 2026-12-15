-- Run in SSMS on the application's HotelDB. Read-only, including on older schemas.
SET NOCOUNT ON;
DECLARE @today date = CONVERT(date, DATEADD(hour, 7, SYSUTCDATETIME()));
SELECT DB_NAME() AS DatabaseName, @today AS HotelDate, compatibility_level
FROM sys.databases WHERE database_id = DB_ID();

IF DB_NAME() <> N'HotelDB' OR OBJECT_ID(N'dbo.Discount', N'U') IS NULL
    THROW 50001, 'Select HotelDB with the base schema installed.', 1;

SELECT COUNT(*) AS TotalVouchers FROM dbo.Discount;
IF COL_LENGTH('dbo.Discount','IsArchived') IS NULL
    OR COL_LENGTH('dbo.Discount','ProgramName') IS NULL
    OR COL_LENGTH('dbo.Discount','PerCustomerLimit') IS NULL
    OR COL_LENGTH('dbo.Discount','Campaign') IS NULL
    OR OBJECT_ID(N'dbo.DiscountRoomType', N'U') IS NULL
    THROW 50002, 'Missing voucher schema. Check HotelPage/src/main/resources/db/voucher_campaign.sql.', 1;

-- Defer compilation until the migration checks pass. Mirrors DiscountDAO.loadPromotions(true).
EXEC sys.sp_executesql N'
SELECT d.Code, d.Quantity, d.StartDate, d.EndDate, d.SaleOff, rooms.RoomNames
FROM dbo.Discount d
OUTER APPLY (
    SELECT STRING_AGG(NULLIF(TRIM(CONVERT(nvarchar(max), r.Name)), N''''), N'', '')
        WITHIN GROUP (ORDER BY r.Name) AS RoomNames
    FROM dbo.DiscountRoomType dr JOIN dbo.RoomType r ON dr.RoomTypeID = r.RoomTypeID
    WHERE dr.DiscountID = d.DiscountID AND r.IsActive = 1
) rooms
WHERE d.IsActive = 1 AND d.IsArchived = 0 AND NULLIF(TRIM(d.Code), '''') IS NOT NULL
  AND (d.MinimumAmount IS NULL OR d.MinimumAmount >= 0)
  AND (d.ProgramName IS NULL OR (NULLIF(TRIM(d.ProgramName), N'''') IS NOT NULL
       AND d.PerCustomerLimit > 0 AND d.SaleOff <= 100 AND rooms.RoomNames IS NOT NULL))
  AND d.Quantity > 0 AND d.SaleOff > 0
  AND (d.MaximumDiscount IS NULL OR d.MaximumDiscount >= 1)
  AND (d.StartDate IS NULL OR d.StartDate <= @today)
  AND (d.EndDate IS NULL OR d.EndDate >= @today)
ORDER BY CASE WHEN d.ProgramName IS NULL AND d.SaleOff > 20 THEN 20 ELSE d.SaleOff END DESC,
         d.DiscountID DESC', N'@today date', @today;
