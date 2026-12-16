-- Chỉ quay lui khi chưa sử dụng chính sách mới. Giữ dữ liệu nếu đã vận hành.
SET XACT_ABORT ON;
BEGIN TRAN;
IF EXISTS(SELECT 1 FROM dbo.GuestStayChange) OR EXISTS(SELECT 1 FROM dbo.StayCharge WHERE GuestBase IS NOT NULL OR Kind='extra_guest')
 OR EXISTS(SELECT 1 FROM dbo.BookingDetail WHERE AdultFee IS NOT NULL)
 OR EXISTS(SELECT 1 FROM dbo.RoomType WHERE IncludedAdults<>Capacity)
 THROW 51000,N'Đã phát sinh dữ liệu mới. Không thể quay lui tự động.',1;
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_Kind;
ALTER TABLE dbo.StayCharge WITH CHECK ADD CONSTRAINT CK_StayCharge_Kind
 CHECK (Kind IN ('service','rental','damage','adjustment','extension'));
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_StayCharge_ExtensionRequest;
EXEC(N'ALTER TABLE dbo.StayCharge ADD CONSTRAINT CK_StayCharge_ExtensionRequest CHECK (
        (ExtensionRequestType IS NULL AND ExtensionRequestAmount IS NULL AND (CancelState IS NULL OR CancelState<>''pending''))
        OR (Kind=''extension'' AND CancelState IS NOT NULL AND ExtensionRequestType IS NOT NULL
          AND ExtensionRequestType IN (''refund'',''reduction'') AND ExtensionRequestAmount IS NOT NULL
          AND ExtensionRequestAmount>0 AND ExtensionRequestAmount<=Amount))');
ALTER TABLE dbo.StayCharge DROP CONSTRAINT CK_GuestFeeRange;
IF COL_LENGTH('dbo.BookingDetail','AllocatedIncluded') IS NOT NULL
 EXEC(N'ALTER TABLE dbo.BookingDetail DROP COLUMN AllocatedIncluded;');
DROP TABLE dbo.GuestStayChange;
ALTER TABLE dbo.StayCharge DROP COLUMN GuestFrom,GuestTo,GuestExtensionID,GuestIncluded,GuestAdults,GuestChildren,GuestInfants,GuestBase,GuestReversed;
ALTER TABLE dbo.BookingDetail DROP COLUMN BookedIncludedAdults,AdultFee,AllocatedFee;
ALTER TABLE dbo.RoomType DROP COLUMN IncludedAdults;
COMMIT;
