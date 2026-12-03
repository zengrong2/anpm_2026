package com.wdkj.plugs.systemlog.service;



public interface ISystemLogService {

   void saveLog(Integer logLevel,String logInfo,String logSource,String logType,String moduleName,String className,String methodName);

}
