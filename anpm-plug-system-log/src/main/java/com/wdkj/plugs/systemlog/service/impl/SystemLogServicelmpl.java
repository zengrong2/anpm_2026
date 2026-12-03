package com.wdkj.plugs.systemlog.service.impl;


import com.wdkj.plugs.model.po.SystemLogPo;
import com.wdkj.plugs.systemlog.dao.ISystemLogDao;
import com.wdkj.plugs.systemlog.enu.LogTypeEnum;
import com.wdkj.plugs.systemlog.service.ISystemLogService;
import com.wdkj.plugs.utils.date.DateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

@Service
public class SystemLogServicelmpl implements ISystemLogService {
    protected static final Logger logger = LoggerFactory.getLogger(SystemLogServicelmpl.class);

    @Autowired
    private ISystemLogDao systemLogDao;

    public static boolean LoggInfo = false;

    public static boolean LoggDebug = false;

    @Override
    public void saveLog(Integer logLevel, String logInfo, String logSource, String logType, String moduleName, String className,
                        String methodName) {
        if (logType.equals(LogTypeEnum.LOG_TYPE_INFO.lable()) && !LoggInfo) {
            return;
        }
        try {
            SystemLogPo log = new SystemLogPo();
            log.setLogLevel(logLevel);
            log.setLogInfo(logInfo);
            log.setLogSource(logSource);
            log.setLogType(logType);
            log.setModuleName(moduleName);
            log.setClassName(className);
            log.setMethodName(methodName);
            log.setCreateTime(DateUtil.getNowTime());
            systemLogDao.save(log);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

}
