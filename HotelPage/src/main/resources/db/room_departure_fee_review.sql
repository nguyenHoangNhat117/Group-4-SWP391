-- Run after room_departure_follow_up_v2.sql. Safe to rerun to add vacant_no_basis.
-- Preserves all rows, balances and existing history; only extends the Finding CHECK.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.RoomDepartureLog','AssignedTo') IS NULL
    THROW 50001, 'Run room_departure_follow_up_v2.sql first.', 1;
DECLARE @findingChecks nvarchar(max) = N'';
SELECT @findingChecks = @findingChecks + N'ALTER TABLE dbo.RoomDepartureLog DROP CONSTRAINT ' + QUOTENAME(name) + N';'
FROM sys.check_constraints
WHERE parent_object_id=OBJECT_ID('dbo.RoomDepartureLog') AND definition LIKE '%Finding%';
IF @findingChecks<>N'' EXEC sys.sp_executesql @findingChecks;
ALTER TABLE dbo.RoomDepartureLog WITH CHECK ADD CONSTRAINT CK_RoomDeparture_Finding
CHECK (Finding IN ('unreachable','still_in','vacant_unknown','vacant_verified','recheck','waived','extended','vacant_pending','vacant_assessed','vacant_no_basis'));
COMMIT;
