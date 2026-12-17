-- Run on the application database after the four cleanup migrations.
SET NOCOUNT ON;
IF OBJECT_ID(N'dbo.StayDamageRate') IS NOT NULL
    OR OBJECT_ID(N'dbo.BookingEquipment') IS NOT NULL
    OR COL_LENGTH(N'dbo.RoomSupply', N'LegacyRateID') IS NOT NULL
    OR COL_LENGTH(N'dbo.StayCharge', N'DamageRateID') IS NOT NULL
    OR COL_LENGTH(N'dbo.BookingDetail', N'GuestName') IS NOT NULL
    OR COL_LENGTH(N'dbo.RoomFloor', N'RequiredRoomTypeID') IS NOT NULL
    OR COL_LENGTH(N'dbo.Equipment', N'DailyRentalPrice') IS NOT NULL
    OR COL_LENGTH(N'dbo.AccountContact', N'Country') IS NOT NULL
    OR COL_LENGTH(N'dbo.AccountContact', N'City') IS NOT NULL
    OR COL_LENGTH(N'dbo.AccountContact', N'Street') IS NOT NULL
    OR COL_LENGTH(N'dbo.Customer', N'Country') IS NOT NULL
    OR COL_LENGTH(N'dbo.Customer', N'City') IS NOT NULL
    OR COL_LENGTH(N'dbo.Customer', N'Street') IS NOT NULL
    OR COL_LENGTH(N'dbo.Booking', N'ContactCountry') IS NOT NULL
    THROW 51270, 'Legacy tables or columns remain.', 1;
IF NOT EXISTS (
    SELECT 1 FROM sys.check_constraints
    WHERE parent_object_id = OBJECT_ID(N'dbo.RoomFloor')
      AND name = N'CK_RoomFloor_Layout' AND is_disabled = 0 AND is_not_trusted = 0
)
    THROW 51271, 'Floor constraint missing, disabled or not trusted.', 1;

SELECT DB_NAME() AS DatabaseName, COUNT(DISTINCT t.object_id) AS TableCount, COUNT(*) AS ColumnCount
FROM sys.tables t JOIN sys.columns c ON c.object_id = t.object_id;
SELECT COUNT(*) AS Accounts, COUNT(ContactVersion) AS ContactVersions FROM dbo.AccountContact;
SELECT COUNT(*) AS Customers, COUNT(UserID) AS LinkedCustomers FROM dbo.Customer;
SELECT COUNT(*) AS Bookings, COUNT(ContactName) AS ContactNames, COUNT(ContactPhone) AS ContactPhones,
       COUNT(ContactEmail) AS ContactEmails, SUM(TotalPrice) AS BookingTotal FROM dbo.Booking;
SELECT COUNT(*) AS EquipmentCount, SUM(StockQuantity) AS TotalStock, SUM(MaxCompensation) AS TotalCap
FROM dbo.Equipment;
SELECT COUNT(*) AS BookingDetails FROM dbo.BookingDetail;
SELECT FloorNumber, MaxRooms, IsActive FROM dbo.RoomFloor ORDER BY FloorNumber;
SELECT COUNT(*) AS Supplies FROM dbo.RoomSupply;
SELECT COUNT(*) AS Charges, SUM(Amount) AS ChargeTotal FROM dbo.StayCharge;
-- No constraint violation rows expected.
DBCC CHECKCONSTRAINTS WITH ALL_CONSTRAINTS, NO_INFOMSGS;
