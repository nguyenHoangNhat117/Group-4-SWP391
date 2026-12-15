:ON ERROR EXIT
USE [HotelDB];
GO
:r HotelPage/src/main/resources/db/voucher_campaign.sql
GO
:r scripts/sync-demo-vouchers.sql
GO
:r scripts/check-customer-vouchers.sql
GO
