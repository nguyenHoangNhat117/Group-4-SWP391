-- LOCAL DEMO ONLY. Disables other active codes. Run voucher_campaign.sql first.
-- Save as UTF-8 with BOM for SSMS. Use sqlcmd -f 65001 on the command line.
SET NOCOUNT ON;
SET XACT_ABORT ON;
SET ANSI_NULLS ON;
SET ANSI_PADDING ON;
SET ANSI_WARNINGS ON;
SET ARITHABORT ON;
SET CONCAT_NULL_YIELDS_NULL ON;
SET QUOTED_IDENTIFIER ON;
SET NUMERIC_ROUNDABORT OFF;
IF DB_NAME() <> N'HotelDB' OR @@TRANCOUNT <> 0
    THROW 51000, 'Run on a local demo HotelDB outside any transaction.', 1;

DECLARE @offers TABLE (Code nvarchar(50) PRIMARY KEY, Rate int, Starts date,
    MinimumAmount int, MaximumDiscount int, CustomerLimit int);
INSERT @offers VALUES
    (N'DECEMBER2026',    20, '20261210',  30000,  10000, 1),
    (N'DECEMBER2026I',   25, '20261210',  50000,  15000, 2),
    (N'DECEMBER2026II',  30, '20261210', 100000,  30000, 3),
    (N'DECEMBER2026III', 35, '20261214', 300000, 100000, 1);
DECLARE @rooms TABLE (Code nvarchar(50), RoomName nvarchar(100));
INSERT @rooms VALUES
    (N'DECEMBER2026', N'Deluxe'), (N'DECEMBER2026', N'Standard'),
    (N'DECEMBER2026I', N'Deluxe'), (N'DECEMBER2026I', N'Premier'),
    (N'DECEMBER2026I', N'Standard'), (N'DECEMBER2026II', N'Executive'),
    (N'DECEMBER2026II', N'Premier'), (N'DECEMBER2026III', N'Grand Family Suite'),
    (N'DECEMBER2026III', N'Presidential Suite');

BEGIN TRANSACTION;
IF EXISTS (SELECT 1 FROM @rooms m WHERE
    (SELECT COUNT(*) FROM dbo.RoomType r WITH (HOLDLOCK)
     WHERE r.Name = m.RoomName AND r.IsActive = 1) <> 1)
    THROW 51001, 'Expected one active room per name: Deluxe, Premier, Standard, Executive, Grand Family Suite, Presidential Suite.', 1;

IF EXISTS (SELECT 1 FROM dbo.Discount d WITH (UPDLOCK, HOLDLOCK)
    JOIN dbo.Payment p WITH (HOLDLOCK) ON p.DiscountID = d.DiscountID
    WHERE d.IsActive = 1 AND p.PaymentStatus = 'pending')
    THROW 51002, 'An active voucher has a pending payment. No vouchers changed.', 1;

-- Keep matching versions. Retire changed versions instead of overwriting payment history.
UPDATE d SET IsActive = 0
FROM dbo.Discount d
LEFT JOIN @offers o ON d.Code = o.Code
WHERE d.IsActive = 1 AND (
    o.Code IS NULL OR EXISTS (
        SELECT d.Code COLLATE Latin1_General_100_BIN2, d.Quantity, d.SaleOff, d.StartDate,
               d.EndDate, d.MinimumAmount, d.MaximumDiscount, d.Campaign, d.ProgramName,
               d.PerCustomerLimit, d.IsArchived
        EXCEPT
        SELECT o.Code, 10, o.Rate, o.Starts, CAST('20261231' AS date),
               o.MinimumAmount, o.MaximumDiscount, 'GENERAL', N'Ưu đãi UC55', o.CustomerLimit, 0
    ) OR EXISTS (SELECT 1 FROM dbo.Payment p WHERE p.DiscountID = d.DiscountID
                 AND p.PaymentStatus IN ('paid','refunded'))
    OR EXISTS (
        SELECT dr.RoomTypeID FROM dbo.DiscountRoomType dr WHERE dr.DiscountID = d.DiscountID
        EXCEPT
        SELECT r.RoomTypeID FROM @rooms m JOIN dbo.RoomType r ON r.Name = m.RoomName
        WHERE m.Code = o.Code AND r.IsActive = 1
    ));

INSERT dbo.Discount (Code, Quantity, SaleOff, StartDate, EndDate, MinimumAmount,
    MaximumDiscount, IsActive, Campaign, ProgramName, PerCustomerLimit, IsArchived)
SELECT o.Code, 10, o.Rate, o.Starts, '20261231', o.MinimumAmount, o.MaximumDiscount,
       1, 'GENERAL', N'Ưu đãi UC55', o.CustomerLimit, 0
FROM @offers o
WHERE NOT EXISTS (SELECT 1 FROM dbo.Discount d WHERE d.Code = o.Code AND d.IsActive = 1);

INSERT dbo.DiscountRoomType (DiscountID, RoomTypeID)
SELECT d.DiscountID, r.RoomTypeID FROM @rooms m
JOIN dbo.Discount d ON d.Code = m.Code AND d.IsActive = 1
JOIN dbo.RoomType r ON r.Name = m.RoomName AND r.IsActive = 1
EXCEPT SELECT DiscountID, RoomTypeID FROM dbo.DiscountRoomType;
COMMIT TRANSACTION;
