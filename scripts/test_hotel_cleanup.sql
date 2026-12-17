-- Run on the application database after the three cleanup migrations.
SET NOCOUNT ON;
IF OBJECT_ID(N'dbo.StayDamageRate') IS NOT NULL
    OR OBJECT_ID(N'dbo.BookingEquipment') IS NOT NULL
    OR COL_LENGTH(N'dbo.RoomSupply', N'LegacyRateID') IS NOT NULL
    OR COL_LENGTH(N'dbo.StayCharge', N'DamageRateID') IS NOT NULL
    OR COL_LENGTH(N'dbo.BookingDetail', N'GuestName') IS NOT NULL
    OR COL_LENGTH(N'dbo.RoomFloor', N'RequiredRoomTypeID') IS NOT NULL
    OR COL_LENGTH(N'dbo.Equipment', N'DailyRentalPrice') IS NOT NULL
    THROW 51270, 'Legacy tables or columns remain.', 1;
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'dbo.RoomFloor')
      AND name = N'CK_RoomFloor_Layout' AND is_disabled = 0 AND is_not_trusted = 0
)
    THROW 51271, 'Floor constraint missing, disabled or not trusted.', 1;

SELECT DB_NAME() AS DatabaseName, COUNT(DISTINCT t.object_id) AS TableCount, COUNT(*) AS ColumnCount
FROM sys.tables t JOIN sys.columns c ON c.object_id = t.object_id;
SELECT COUNT(*) AS EquipmentCount, SUM(StockQuantity) AS TotalStock, SUM(MaxCompensation) AS TotalCap
FROM dbo.Equipment;
SELECT COUNT(*) AS BookingDetails FROM dbo.BookingDetail;
SELECT FloorNumber, MaxRooms, IsActive FROM dbo.RoomFloor ORDER BY FloorNumber;
SELECT COUNT(*) AS Supplies FROM dbo.RoomSupply;
SELECT COUNT(*) AS Charges, SUM(Amount) AS ChargeTotal FROM dbo.StayCharge;
-- No constraint violation rows expected.
DBCC CHECKCONSTRAINTS WITH ALL_CONSTRAINTS, NO_INFOMSGS;
