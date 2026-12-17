-- Run against an existing application database before deploying the new code.
SET XACT_ABORT ON;
BEGIN TRANSACTION;

IF OBJECT_ID(N'dbo.RoomMaintenance', N'U') IS NOT NULL
BEGIN
    DECLARE @today date = CONVERT(date, DATEADD(minute, 420, SYSUTCDATETIME()));
    DECLARE @check nvarchar(max) = N'
        IF EXISTS (SELECT 1 FROM dbo.RoomMaintenance WITH (TABLOCKX, HOLDLOCK)
                   WHERE CancelledAt IS NULL AND ReopensOn > @today'
        + CASE WHEN COL_LENGTH(N'dbo.RoomMaintenance', N'EndedAt') IS NULL
               THEN N'' ELSE N' AND EndedAt IS NULL' END
        + N') THROW 51001, ''Resolve active or future room closures before removing the schedule.'', 1;';
    EXEC sys.sp_executesql @check, N'@today date', @today;
    DROP TABLE dbo.RoomMaintenance;
END;

-- Keep legacy closed rooms unavailable until explicitly reopened.
UPDATE dbo.Room SET Status = 'out_of_service' WHERE Status = 'maintenance';
ALTER TABLE dbo.Room DROP CONSTRAINT IF EXISTS CK_Room_Status;
ALTER TABLE dbo.Room WITH CHECK ADD CONSTRAINT CK_Room_Status
    CHECK (Status IN ('available', 'out_of_service'));

COMMIT;
