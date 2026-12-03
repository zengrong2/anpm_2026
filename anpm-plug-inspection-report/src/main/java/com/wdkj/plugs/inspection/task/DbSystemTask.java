package com.wdkj.plugs.inspection.task;

import com.wdkj.plugs.inspection.config.DbSystemConfig;
import com.wdkj.plugs.inspection.dao.mysql.MonitorDao;
import com.wdkj.plugs.inspection.entrty.MonitorServerInfo;
import com.wdkj.plugs.inspection.entrty.Result;
import com.wdkj.plugs.inspection.entrty.StateMsg;
import com.wdkj.plugs.inspection.entrty.SystemResourceRet;
import com.wdkj.plugs.inspection.enums.StateEnum;
import com.wdkj.plugs.inspection.enums.TaskEnum;
import com.wdkj.plugs.inspection.service.DbSystemService;
import org.apache.commons.lang3.tuple.ImmutablePair;
import org.apache.commons.lang3.tuple.Pair;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author wangzx
 * @date 2025/3/18 10:14
 * @desciption: 数据库系统任务
 */
@Component
public class DbSystemTask implements BaseTask {
    private final static Logger LOGGER = LoggerFactory.getLogger(DbSystemTask.class);

    @Autowired
    private DbSystemConfig dbSystemConfig;

    @Autowired
    private DbSystemService dbSystemService;

    @Override
    public Pair<LinkedHashMap<String, StateMsg>, LinkedHashMap<String, LinkedHashMap<String, StateMsg>>> doTask() {

        LinkedHashMap<String, StateMsg> main = new LinkedHashMap<>();
        LinkedHashMap<String, LinkedHashMap<String, StateMsg>> sub = new LinkedHashMap<>();

        LOGGER.info("数据库系统任务开始");
        LOGGER.info("{}", dbSystemConfig);
        List<Map<String, Object>> dbList = dbSystemConfig.getDb();

        dbList.forEach(
                db -> {
                    StateMsg cpuRet, menRet, processRet, diskRet = null;

                    String serverName = (String) db.get("serverName");
                    MonitorServerInfo serverInfo = dbSystemService.getServerInfo(serverName);
                    LinkedHashMap<String, StateMsg> sub2 = new LinkedHashMap<>();
                    String dbName = (String) db.get("dbName");
                    if (serverInfo == null) {
                        String s = "没有找到【" + dbName + "】所在服务【" + serverName + "】";
                        cpuRet = new StateMsg(StateEnum.ABNORMAL.code, s);
                        menRet = new StateMsg(StateEnum.ABNORMAL.code, s);
                        processRet = new StateMsg(StateEnum.ABNORMAL.code, s);
                        diskRet = new StateMsg(StateEnum.ABNORMAL.code, s);
                    } else {
                        cpuRet = dbSystemService.checkCpu(serverInfo.getId(), dbName, (Map<String, Object>) db.get("cpu"));
                        menRet = dbSystemService.checkMem(serverInfo.getId(), dbName, (Map<String, Object>) db.get("men"));
                        processRet = dbSystemService.checkProcess(serverInfo, dbName);
                        diskRet = dbSystemService.checkDisk(serverInfo, dbName, (Map<String, Object>) db.get("disk"));
                    }
                    main.put(dbName, buildMainRet(sub2, new StateMsg[]{
                            cpuRet, menRet, processRet, diskRet
                    }, new String[]{"Cpu使用率", "Men使用率", "进程", "磁盘空间使用率"}));
                    sub.put(dbName, sub2);
                }
        );
        LOGGER.info("数据库系统任务结束");
        return new ImmutablePair<>(main, sub);
    }

    @Override
    public TaskEnum getInfo() {
        return TaskEnum.DB_SYSTEM;
    }

    private StateMsg buildMainRet(LinkedHashMap<String, StateMsg> sub, StateMsg[] stateMsg, String[] msg) {
        StringBuilder str = new StringBuilder();
        StateEnum stateEnum = StateEnum.NORMAL;
        for (int i = 0; i < stateMsg.length; i++) {
            if (stateMsg[i].getState() == StateEnum.ABNORMAL.code) {
                stateEnum = StateEnum.ABNORMAL;
                str.append(msg[i]).append("异常");
            }
            sub.put(msg[i], stateMsg[i]);
        }
        return new StateMsg(stateEnum.code, str.toString());
    }

}
