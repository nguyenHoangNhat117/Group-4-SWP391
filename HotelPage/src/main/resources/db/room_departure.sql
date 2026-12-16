-- Sau room_stays, guest_stay, late_checkout và departure_follow_up.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.RoomDepartureLog','U') IS NULL
BEGIN
 CREATE TABLE dbo.RoomDepartureLog (
  LogID bigint IDENTITY PRIMARY KEY,
  BookingDetailID int NOT NULL REFERENCES dbo.BookingDetail(BookingDetailID),
  DueDate date NOT NULL,
  Finding varchar(24) NOT NULL CHECK (Finding IN ('unreachable','still_in','vacant_unknown','vacant_verified','recheck','waived','extended')),
  ObservedLocal datetime2(0) NULL,
  Note nvarchar(500) NOT NULL,
  ActorID int NOT NULL REFERENCES dbo.[User](UserID),
  RecordedUTC datetime2 NOT NULL DEFAULT SYSUTCDATETIME(),
  RequestKey varchar(36) NOT NULL UNIQUE
 );
 CREATE INDEX IX_RoomDeparture_Current ON dbo.RoomDepartureLog(BookingDetailID,DueDate,LogID DESC);
END;
COMMIT;
