package com.wdkj.plugs.inspection.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.date.DateUtil;
import com.wdkj.plugs.inspection.dao.mysql.MonitorDao;
import com.wdkj.plugs.inspection.entrty.MonitorServerInfo;
import com.wdkj.plugs.inspection.entrty.Result;
import com.wdkj.plugs.inspection.entrty.SshReturn;
import com.wdkj.plugs.inspection.entrty.StateMsg;
import com.wdkj.plugs.inspection.enums.StateEnum;
import com.wdkj.plugs.inspection.service.DbSystemService;
import com.wdkj.plugs.inspection.util.SshUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.util.Date;
import java.util.List;
import java.util.Map;

/**
 * @author wangzx
 * @date 2025/3/18 10:24
 * @desciption: TODO
 */
@Service
public class DbSystemServiceImpl extends BaseServiceImpl implements DbSystemService {
    private final static Logger LOGGER = LoggerFactory.getLogger(DbSystemServiceImpl.class);

    @Override
    public StateMsg checkCpu(Integer serverId, String dbName, Map<String, Object> cpu) {
        Integer cycle = (Integer) cpu.get("cycle");
        Integer threshold = (Integer) cpu.get("threshold");
        List<Map<String, Object>> dbCpu = monitorDao.checkDb(cycle, serverId, dbName);
        if (CollUtil.isEmpty(dbCpu)) {
            return new StateMsg(StateEnum.ABNORMAL.code, "未获取到【" + dbName + "】的CPU监控信息");
        }
        Integer createTs = (Integer) dbCpu.get(0).get("create_ts");
        if (System.currentTimeMillis() / 1000 - createTs > 60 * 10 * 10) {
            String format = DateUtil.format(new Date(createTs), "yyyy-MM-dd HH:mm:ss");
            return new StateMsg(StateEnum.ABNORMAL.code, "【" + dbName + "】的最近一条CPU监控信息记录时间为【" + format + "】");
        }

        for (Map<String, Object> map : dbCpu) {
            Float cpu1 = (Float) map.get("cpu");
            if (cpu1 < threshold) {
                return new StateMsg(StateEnum.NORMAL.code, "");
            }
        }
        return new StateMsg(StateEnum.ABNORMAL.code, "【" + dbName + "】连续【" + cycle + "】cpu使用率大于【" + threshold + "】");
    }

    @Override
    public StateMsg checkMem(Integer serverId, String dbName, Map<String, Object> mem) {
        Integer cycle = (Integer) mem.get("cycle");
        Integer threshold = (Integer) mem.get("threshold");
        List<Map<String, Object>> dbMen = monitorDao.checkDb(cycle, serverId, dbName);
        if (CollUtil.isEmpty(dbMen)) {
            return new StateMsg(StateEnum.ABNORMAL.code, "未获取到【" + dbName + "】的Mem监控信息");
        }
        Integer createTs = (Integer) dbMen.get(0).get("create_ts");
        if (System.currentTimeMillis() / 1000 - createTs > 60 * 10 * 10) {
            String format = DateUtil.format(new Date(createTs), "yyyy-MM-dd HH:mm:ss");
            return new StateMsg(StateEnum.ABNORMAL.code, "【" + dbName + "】的最近一条Mem监控信息记录时间为【" + format + "】");
        }

        for (Map<String, Object> map : dbMen) {
            Float cpu1 = (Float) map.get("mem");
            if (cpu1 < threshold) {
                return new StateMsg(StateEnum.NORMAL.code, "");
            }
        }
        return new StateMsg(StateEnum.ABNORMAL.code, "【" + dbName + "】连续【" + cycle + "】mem使用率大于【" + threshold + "】");
    }

    @Override
    public StateMsg checkDisk(MonitorServerInfo serverInfo, String dbName, Map<String, Object> disk) {
        String path = (String) disk.get("path");
        String threshold = (String) disk.get("threshold");
        SshReturn sshReturn;
        if (threshold.endsWith("%")) {
            sshReturn = SshUtils.doSsh(serverInfo.getUserName(), serverInfo.getUserPass(), serverInfo.getIp(), serverInfo.getPort(), SshUtils.getDiskUsageCmd(path));
        } else {
            sshReturn = SshUtils.doSsh(serverInfo.getUserName(), serverInfo.getUserPass(), serverInfo.getIp(), serverInfo.getPort(), SshUtils.getDiskCmd(path));
        }
        if (sshReturn.getErrorCode() != 0) {
            return new StateMsg(StateEnum.ABNORMAL.code, "获取【" + dbName + "】的 【" + path + "】失败");
        }
        double thresholdD = Double.parseDouble(threshold.substring(0, threshold.length() - 1));
        double diskUsage = Double.parseDouble(sshReturn.getResult());
        if (diskUsage > thresholdD) {
            String diskUsageStr = "";
            if (threshold.endsWith("%")) {
                diskUsageStr = diskUsage + "%";
            } else {
                diskUsageStr = diskUsage + "GB";
            }
            return new StateMsg(StateEnum.ABNORMAL.code, "获取【" + dbName + "】的 【" + path + "】使用【" + diskUsageStr + "】大于阈值【" + threshold + "】");
        } else {
            return new StateMsg(StateEnum.NORMAL.code, "");
        }
    }
}
