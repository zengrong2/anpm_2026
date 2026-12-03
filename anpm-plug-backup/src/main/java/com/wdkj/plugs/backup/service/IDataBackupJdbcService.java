package com.wdkj.plugs.backup.service;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.DatabaseBackup;

public interface IDataBackupJdbcService {


	Result<?> backup(String startTime, String endTime, String dateValue, String serverIp,
					 String serverUserName, String serverPassword, String serverDestDir,
					 Integer type, DatabaseBackup backup) throws Exception;

	String getPercent(String dateValue);


}
