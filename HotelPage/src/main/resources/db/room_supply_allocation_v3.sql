-- Apply after room_operations_v2.sql in the application database.
-- Existing stays keep their allocation snapshot and historical reports.
SET NOCOUNT ON;
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.RoomSupply','AdultQty') IS NULL
    THROW 50001, 'Run room_operations_v2.sql first.', 1;
IF COL_LENGTH('dbo.RoomSupply','AllocationBasis') IS NULL
    ALTER TABLE dbo.RoomSupply ADD AllocationBasis varchar(12) NOT NULL
        CONSTRAINT DF_RoomSupply_AllocationBasis DEFAULT 'age';
GO
IF NOT EXISTS(SELECT 1 FROM sys.check_constraints WHERE name='CK_RoomSupply_AllocationBasis' AND parent_object_id=OBJECT_ID('dbo.RoomSupply'))
BEGIN
    -- Shared items and pillows are configured independently for every room type.
    UPDATE dbo.RoomSupply SET AllocationBasis='room_type'
    WHERE RoomQty>0 OR BedQty>0 OR CatalogImageKey='pillow';

    -- Recreate the new room-type defaults from the previously effective quantities.
    DELETE t FROM dbo.RoomTypeSupply t JOIN dbo.RoomSupply s ON s.SupplyID=t.SupplyID;
    INSERT dbo.RoomTypeSupply(RoomTypeID,SupplyID,Quantity)
    SELECT rt.RoomTypeID,s.SupplyID,
        CASE WHEN s.CatalogImageKey='pillow' AND s.RoomQty=0 AND s.BedQty=0 THEN 2*rt.Beds
             ELSE s.RoomQty+s.BedQty*rt.Beds END
    FROM dbo.RoomType rt CROSS JOIN dbo.RoomSupply s
    WHERE s.AllocationBasis='room_type'
      AND (s.CatalogImageKey='pillow' AND s.RoomQty=0 AND s.BedQty=0 OR s.RoomQty+s.BedQty*rt.Beds>0);

    UPDATE dbo.RoomSupply SET AdultQty=0,ChildQty=0,InfantQty=0 WHERE AllocationBasis='room_type';
    UPDATE dbo.RoomSupply SET RoomQty=0,BedQty=0;
    ALTER TABLE dbo.RoomSupply ADD CONSTRAINT CK_RoomSupply_AllocationBasis CHECK (
        AllocationBasis IN ('age','room_type') AND RoomQty=0 AND BedQty=0
        AND (AllocationBasis='age' OR AdultQty=0 AND ChildQty=0 AND InfantQty=0));
END;
COMMIT TRANSACTION;
GO
SELECT AllocationBasis,COUNT(*) AS Items FROM dbo.RoomSupply GROUP BY AllocationBasis;
