-- Only before the first request. Restore the previous application at the same time.
SET XACT_ABORT ON;
BEGIN TRANSACTION;
IF COL_LENGTH('dbo.StayCharge','CancelState') IS NOT NULL
BEGIN
    EXEC(N'IF EXISTS (SELECT 1 FROM dbo.StayCharge WITH(TABLOCKX,HOLDLOCK) WHERE CancelState IS NOT NULL)
        THROW 51001,N''Đã có yêu cầu hủy. Không thể xóa lịch sử duyệt.'',1;');
    ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_CancelState, FK_StayCharge_CancelStaff;
    ALTER TABLE dbo.StayCharge DROP COLUMN CancelState,CancelRequestKey,CancelRequestedBy,CancelRequestedAt,CancelReason;
END;
COMMIT;
