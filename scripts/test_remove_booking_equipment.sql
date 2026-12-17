-- Read-only verification. Compare the totals with the pre-migration snapshot.
SET NOCOUNT ON;
IF OBJECT_ID(N'dbo.BookingEquipment') IS NOT NULL
    THROW 51242, 'BookingEquipment still exists.', 1;
IF EXISTS (SELECT 1 FROM sys.sql_modules WHERE definition LIKE N'%BookingEquipment%')
    THROW 51243, 'A stored SQL module still references BookingEquipment.', 1;

SELECT (SELECT COUNT(*) FROM sys.tables) AS Tables,
       (SELECT COUNT(*) FROM dbo.Equipment) AS Equipment,
       (SELECT COUNT(*) FROM dbo.RoomTypeEquipment) AS RoomTypeEquipment,
       (SELECT COUNT(*) FROM dbo.RoomEquipmentInspection) AS Inspections,
       (SELECT COUNT(*) FROM dbo.RoomEquipmentInspectionItem) AS InspectionItems,
       (SELECT COUNT(*) FROM dbo.StayCharge) AS Charges,
       (SELECT SUM(Amount) FROM dbo.StayCharge) AS ChargeTotal,
       (SELECT COUNT(*) FROM dbo.StayCharge WHERE Kind = 'rental') AS RentalCharges;

-- The handover check should still detect outstanding rentals recorded as charges.
SELECT d.BookingID, d.BookingDetailID
FROM dbo.BookingDetail d
WHERE EXISTS (SELECT 1 FROM dbo.StayCharge s
              WHERE s.BookingDetailID = d.BookingDetailID
                AND s.Kind = 'rental' AND s.StockReleased = 0);

-- Expect no violation rows.
DBCC CHECKCONSTRAINTS WITH ALL_CONSTRAINTS, NO_INFOMSGS;
