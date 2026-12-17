-- Run ONLY on the local copy made by hotel_rooms_clone.sql.
-- Existing IDs follow the live catalog and its original hotel image mappings.
USE [HotelDB_Rooms];
SET XACT_ABORT ON;
SET NOCOUNT ON;
IF DB_NAME() <> N'HotelDB_Rooms' THROW 51110, 'Unexpected target database.', 1;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.RoomServiceEventArchive') IS NOT NULL
    THROW 51111, 'Room migration has already run.', 1;

DECLARE @types TABLE (
    ID int PRIMARY KEY, Name nvarchar(50), Description nvarchar(250), Nightly int,
    Beds int, Adults int, Children int, Infants int, Picture nvarchar(255)
);
INSERT @types VALUES
(11,N'Standard',N'Phòng 22 m² với một giường đôi 1,6 m, bàn làm việc, tủ lạnh mini và phòng tắm vòi sen. Phù hợp cho một hoặc hai khách lưu trú ngắn ngày.',750000,1,2,0,1,N'roomType/room-type-1860201856034769028.jpg'),
(1,N'Deluxe',N'Phòng 30 m² có giường King 1,8 m, góc đọc sách cạnh cửa sổ nhìn ra thành phố, bàn làm việc và phòng tắm riêng. Trẻ em ở cùng giường với bố mẹ.',1100000,1,2,1,1,N'roomType/room-type-9908644761877892853.jpg'),
(2,N'Premier',N'Phòng 36 m² với hai giường đôi 1,4 m, khu vực tiếp khách cạnh cửa sổ lớn, máy pha cà phê và phòng tắm riêng. Phù hợp cho hai khách hoặc gia đình nhỏ.',1450000,2,2,1,1,N'roomType/room-type-9642366532378582367.jpg'),
(3,N'Executive',N'Phòng 42 m² có giường King, sofa giường cho khách thứ ba, bàn làm việc rộng, máy lọc không khí và máy pha cà phê viên nén. Phù hợp cho khách công tác dài ngày.',1950000,2,3,1,1,N'roomType/room-type-12318579282992532771.jpg'),
(4,N'Grand Family Suite',N'Căn suite 68 m² gồm hai phòng ngủ, mỗi phòng một giường King, phòng khách chung và góc ăn uống. Trẻ em có thể ngủ cùng bố mẹ. Phù hợp cho gia đình nhiều thế hệ.',3200000,2,4,2,2,N'roomType/room-type-4005084604540436904.jpg'),
(5,N'President Suite',N'Căn suite 125 m² trên tầng 6 với hai phòng ngủ, một giường King và hai giường Queen, phòng khách lớn, khu vực ăn uống, máy pha espresso và tầm nhìn toàn cảnh thành phố.',6500000,3,6,2,2,N'roomType/room-type-1312400881820342728.jpeg');

IF EXISTS (SELECT 1 FROM @types t LEFT JOIN dbo.RoomType r ON r.RoomTypeID=t.ID
           WHERE r.RoomTypeID IS NULL OR ISNULL(r.Picture,'')<>t.Picture)
    THROW 51112, 'Check original room IDs and pictures before migrating.', 1;

DECLARE @plan TABLE (RoomNumber int PRIMARY KEY, RoomTypeID int NOT NULL);
INSERT @plan VALUES
(101,11),(102,11),(103,11),(104,11),(105,11),
(201,1),(202,1),(203,1),(204,1),(205,1),
(301,2),(302,2),(303,2),(304,2),(305,2),
(401,3),(402,3),(403,3),(404,3),(405,3),
(501,4),(502,4),(503,4),(504,2),(505,2),
(601,5),(602,2),(603,3),(604,4),(605,4);

-- Refuse a changed source if an existing obligation would be compromised.
IF EXISTS (
    SELECT 1 FROM dbo.BookingDetail d JOIN dbo.Booking b ON b.BookingID=d.BookingID
    LEFT JOIN @plan p ON p.RoomNumber=d.RoomNumber
    LEFT JOIN @types t ON t.ID=d.RoomTypeID
    WHERE b.Status IN ('pending','confirmed','checked_in') AND
        (t.ID IS NULL OR (d.RoomNumber IS NOT NULL AND (p.RoomNumber IS NULL OR p.RoomTypeID<>t.ID))
         OR d.BookedAdults>t.Adults OR d.BookedChildren>t.Children OR d.BookedInfants>t.Infants
         OR d.ActualAdults>t.Adults OR d.ActualChildren>t.Children OR d.ActualInfants>t.Infants))
    THROW 51113, 'Active reservation conflicts with new allocation.', 1;
IF EXISTS (SELECT 1 FROM dbo.BookingDetail d LEFT JOIN @plan p ON p.RoomNumber=d.RoomNumber
    WHERE (p.RoomNumber IS NULL AND d.RoomNumber IS NOT NULL AND (d.IsProvisionalRoom=1 OR d.RoomTypeID IS NULL))
       OR (d.RoomTypeID NOT IN (SELECT ID FROM @types)
           AND (p.RoomNumber IS NULL OR NULLIF(TRIM(d.BookedRoomTypeName),'') IS NULL)))
    THROW 51114, 'An old stay needs manual review.', 1;

-- Keep the assigned number for closed stays, even when the physical room is retired.
UPDATE d SET AssignedRoomNumber=COALESCE(d.AssignedRoomNumber,d.RoomNumber),RoomNumber=NULL
FROM dbo.BookingDetail d WHERE d.RoomNumber NOT IN (SELECT RoomNumber FROM @plan);
-- A past VIP stay retains its booked name, original price and physical room.
UPDATE dbo.BookingDetail SET RoomTypeID=NULL WHERE RoomTypeID NOT IN (SELECT ID FROM @types);

CREATE TABLE dbo.RoomServiceEventArchive (
    EventID bigint NOT NULL PRIMARY KEY, RoomNumber int NOT NULL,
    ActorUserID int NOT NULL, CreatedAt datetime2(7) NOT NULL
);
DELETE FROM dbo.RoomServiceEvent
OUTPUT deleted.EventID,deleted.RoomNumber,deleted.ActorUserID,deleted.CreatedAt
INTO dbo.RoomServiceEventArchive(EventID,RoomNumber,ActorUserID,CreatedAt)
WHERE RoomNumber NOT IN (SELECT RoomNumber FROM @plan);

DELETE FROM dbo.Room WHERE RoomNumber NOT IN (SELECT RoomNumber FROM @plan);
UPDATE dbo.RoomFloor SET MaxRooms=10, IsActive=1, RequiredRoomTypeID=NULL WHERE FloorNumber BETWEEN 1 AND 6;
UPDATE r SET RoomTypeID=p.RoomTypeID, FloorNumber=p.RoomNumber/100, Status='available'
FROM dbo.Room r JOIN @plan p ON p.RoomNumber=r.RoomNumber;
INSERT dbo.Room(RoomNumber,RoomTypeID,FloorNumber,Status,NeedsCleaning)
SELECT p.RoomNumber,p.RoomTypeID,p.RoomNumber/100,'available',0 FROM @plan p
WHERE NOT EXISTS (SELECT 1 FROM dbo.Room r WHERE r.RoomNumber=p.RoomNumber);

-- Do not broaden a targeted promotion to all types by removing its last link.
IF EXISTS (SELECT 1 FROM dbo.DiscountRoomType WHERE RoomTypeID NOT IN (SELECT ID FROM @types))
    THROW 51115, 'Check promotions for retired types.', 1;
DELETE FROM dbo.RoomType WHERE RoomTypeID NOT IN (SELECT ID FROM @types);
UPDATE r SET Name=t.Name,Description=t.Description,PricePerNight=t.Nightly,Beds=t.Beds,
    Capacity=t.Adults,IncludedAdults=t.Adults,MaxChildren=t.Children,MaxInfants=t.Infants,
    MaxTotalGuests=t.Adults+t.Children,ChildSurchargePerNight=CASE WHEN t.Children>0 THEN t.Nightly/10 ELSE 0 END,
    IsActive=1
FROM dbo.RoomType r JOIN @types t ON t.ID=r.RoomTypeID;

-- Preserve the existing equipment catalog and all type-to-device mappings.
IF EXISTS (SELECT 1 FROM @types t WHERE NOT EXISTS (
    SELECT 1 FROM dbo.RoomTypeEquipment e WHERE e.RoomTypeID=t.ID))
    THROW 51116, 'Missing amenities.', 1;
IF (SELECT COUNT(*) FROM dbo.RoomType)<>6 OR (SELECT COUNT(*) FROM dbo.Room)<>30
    OR (SELECT COUNT(*) FROM dbo.RoomFloor WHERE IsActive=1 AND MaxRooms=10)<>6
    OR EXISTS (SELECT FloorNumber FROM dbo.Room GROUP BY FloorNumber HAVING COUNT(*)<>5)
    THROW 51117, 'Invalid floor plan.', 1;
IF EXISTS (SELECT BookingDetailID,BookingID,BookedRoomTypeName,PricePerNight,CheckInDate,CheckOutDate,
                  COALESCE(AssignedRoomNumber,RoomNumber) FROM HotelDB.dbo.BookingDetail
           EXCEPT SELECT BookingDetailID,BookingID,BookedRoomTypeName,PricePerNight,CheckInDate,CheckOutDate,
                  COALESCE(AssignedRoomNumber,RoomNumber) FROM dbo.BookingDetail)
    OR (SELECT COUNT(*) FROM dbo.Booking)<>(SELECT COUNT(*) FROM HotelDB.dbo.Booking)
    OR (SELECT COUNT(*) FROM dbo.Payment)<>(SELECT COUNT(*) FROM HotelDB.dbo.Payment)
    OR (SELECT COUNT(*) FROM dbo.RoomServiceEvent)+(SELECT COUNT(*) FROM dbo.RoomServiceEventArchive)
       <>(SELECT COUNT(*) FROM HotelDB.dbo.RoomServiceEvent)
    THROW 51118, 'History verification failed. Check the source for concurrent changes.', 1;
COMMIT;
SELECT t.Name, COUNT(*) AS Rooms, t.PricePerNight FROM dbo.Room r JOIN dbo.RoomType t
ON t.RoomTypeID=r.RoomTypeID GROUP BY t.Name,t.PricePerNight ORDER BY t.PricePerNight;
