package com.wdkj.plugs.inspection.service;

import com.wdkj.plugs.inspection.entrty.MonitorServerInfo;
import com.wdkj.plugs.inspection.entrty.StateMsg;

import java.util.Map;

/**
 * @author wangzx
 * @date 2025/3/18 10:20
 * @desciption: 数据库系统服务
 */
public interface DbSystemService extends BaseService {
    /**
     * 检查cpu
     *
     * @param: [dbName, cpu]
     * @return: com.wdkj.plugs.inspection.entrty.StateMsg
     * @author: wangzx
     * @date: 2025/3/18 10:23
     */
    StateMsg checkCpu(Integer serverId, String dbName, Map<String, Object> cpu);


    /**
     * 检测mem
     *
     * @param: [dbName, mem]
     * @return: com.wdkj.plugs.inspection.entrty.StateMsg
     * @author: wangzx
     * @date: 2025/3/18 10:23
     */
    StateMsg checkMem(Integer serverId, String dbName, Map<String, Object> mem);


    /**
     * 检测disk
     *
     * @param: [dbName, disk]
     * @return: com.wdkj.plugs.inspection.entrty.StateMsg
     * @author: wangzx
     * @date: 2025/3/18 11:11
     */
    StateMsg checkDisk(MonitorServerInfo serverInfo, String dbName, Map<String, Object> disk);

}
