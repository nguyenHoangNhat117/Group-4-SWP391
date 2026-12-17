-- Run once on the local SQL Server 2019 instance, then run hotel_rooms_30.sql.
-- COPY_ONLY keeps the existing backup chain intact. No REPLACE or overwriting files.
USE master;
SET NOCOUNT ON;
IF DB_ID(N'HotelDB_Rooms') IS NOT NULL THROW 51100, 'HotelDB_Rooms already exists.', 1;
IF DB_ID(N'HotelDB') IS NULL THROW 51101, 'HotelDB is missing.', 1;
IF (SELECT COUNT(*) FROM sys.master_files WHERE database_id=DB_ID(N'HotelDB')) <> 2
    THROW 51102, 'Expected one data file and one log file.', 1;
DECLARE @data nvarchar(4000) = CONVERT(nvarchar(3900),SERVERPROPERTY('InstanceDefaultDataPath')),
        @log nvarchar(4000) = CONVERT(nvarchar(3900),SERVERPROPERTY('InstanceDefaultLogPath')),
        @sourceData sysname, @sourceLog sysname;
SELECT @sourceData=name FROM sys.master_files WHERE database_id=DB_ID(N'HotelDB') AND type=0;
SELECT @sourceLog=name FROM sys.master_files WHERE database_id=DB_ID(N'HotelDB') AND type=1;
DECLARE @backup nvarchar(4000)=@data + N'HotelDB_before_rooms_' + CONVERT(nvarchar(36),NEWID()) + N'.bak';
SET @data += N'HotelDB_Rooms.mdf';
SET @log += N'HotelDB_Rooms_log.ldf';
BACKUP DATABASE [HotelDB] TO DISK=@backup WITH COPY_ONLY, CHECKSUM;
RESTORE VERIFYONLY FROM DISK=@backup WITH CHECKSUM;
RESTORE DATABASE [HotelDB_Rooms] FROM DISK=@backup
    WITH MOVE @sourceData TO @data, MOVE @sourceLog TO @log, CHECKSUM, RECOVERY;
SELECT @backup AS LocalBackup, DB_ID('HotelDB_Rooms') AS NewDatabaseID;
