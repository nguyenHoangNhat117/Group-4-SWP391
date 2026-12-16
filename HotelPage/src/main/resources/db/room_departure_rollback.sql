SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF OBJECT_ID('dbo.RoomDepartureLog','U') IS NOT NULL
BEGIN
 IF EXISTS (SELECT 1 FROM dbo.RoomDepartureLog WITH(TABLOCKX,HOLDLOCK))
 THROW 51000,N'Đã có lịch sử xác minh. Không thể xóa dữ liệu.',1;
 DROP TABLE dbo.RoomDepartureLog;
END;
COMMIT;
