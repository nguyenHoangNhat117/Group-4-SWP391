SET XACT_ABORT ON;
BEGIN TRAN;
IF EXISTS(SELECT 1 FROM dbo.StayCharge WITH(TABLOCKX,HOLDLOCK) WHERE Kind='extension')
 THROW 51001,N'Đã có gia hạn mới. Không thể quay lui tự động.',1;
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_Kind;
ALTER TABLE dbo.StayCharge WITH CHECK ADD CONSTRAINT CK_StayCharge_Kind
 CHECK (Kind IN ('service','rental','damage','adjustment'));
-- Leave nullable columns in place. No business records are removed.
COMMIT;
