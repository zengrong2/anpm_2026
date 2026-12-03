package com.wdkj.plugs.monitor.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.MonitorServer;
import com.wdkj.plugs.model.po.MonitorServerSubserver;
import com.wdkj.plugs.model.vo.MonitorServerVo;
import com.wdkj.plugs.monitor.constant.ComConstants;
import com.wdkj.plugs.monitor.dao.IMonitorServerDao;
import com.wdkj.plugs.monitor.service.IMonitorServerService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.security.Sm2Utils;
import com.wdkj.plugs.utils.shell.ShellUtil;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import com.wdkj.plugs.utils.trend.TrendUtils;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.apache.sshd.client.SshClient;
import org.apache.sshd.client.session.ClientSession;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.io.IOException;
import java.text.DecimalFormat;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;


@Service
public class MonitorServerServiceImpl implements IMonitorServerService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(MonitorServerServiceImpl.class);
    @Resource
    private IMonitorServerDao monitorServerMapper;
    @Resource
    public IOrgQueryService orgQueryService;
    @Resource
    private ISecretKeyService secretKeyService;

    private static final int TIMEOUT = 60 * 60 * 1000;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public PageList<Map<String, Object>> list(Integer pageNo, Integer pageSize, String startTime, String endTime) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 处理时间格式
        // startTime+=" 00:00:00";
        // endTime+=" 23:59:59";
        PageList<Map<String, Object>> pageList = monitorServerMapper.queryMonitorByPage(DateUtil.dateToTimeStamp(startTime), DateUtil.dateToTimeStamp(endTime), pageBounds);
        pageList.forEach(it -> {
            if (it.containsKey("activetime") && it.get("activetime") != null) {
                it.put("activeTime", it.get("activetime"));
                it.remove("activetime");
            }
            if (it.containsKey("avgcpuuserate") && it.get("avgcpuuserate") != null) {
                it.put("avgCpuUseRate", it.get("avgcpuuserate"));
                it.remove("avgcpuuserate");
            }
            if (it.containsKey("avgmaxavguserate") && it.get("avgmaxavguserate") != null) {
                it.put("avgMaxAvgUseRate", it.get("avgmaxavguserate"));
                it.remove("avgmaxavguserate");
            }
            if (it.containsKey("avgmaxmaxuserate") && it.get("avgmaxmaxuserate") != null) {
                it.put("avgMaxMaxUseRate", it.get("avgmaxmaxuserate"));
                it.remove("avgmaxmaxuserate");
            }
            if (it.containsKey("avgmaxminuserate") && it.get("avgmaxminuserate") != null) {
                it.put("avgMaxMinUseRate", it.get("avgmaxminuserate"));
                it.remove("avgmaxminuserate");
            }
            if (it.containsKey("avgmaxstorage") && it.get("avgmaxstorage") != null) {
                it.put("avgMaxStorage", it.get("avgmaxstorage"));
                it.remove("avgmaxstorage");
            }
            if (it.containsKey("avgmemoryuserate") && it.get("avgmemoryuserate") != null) {
                it.put("avgMemoryUseRate", it.get("avgmemoryuserate"));
                it.remove("avgmemoryuserate");
            }
            if (it.containsKey("maxcpuuserate") && it.get("maxcpuuserate") != null) {
                it.put("maxCpuUseRate", it.get("maxcpuuserate"));
                it.remove("maxcpuuserate");
            }
            if (it.containsKey("maxmemoryuserate") && it.get("maxmemoryuserate") != null) {
                it.put("maxMemoryUseRate", it.get("maxmemoryuserate"));
                it.remove("maxmemoryuserate");
            }
            if (it.containsKey("mincpuuserate") && it.get("mincpuuserate") != null) {
                it.put("minCpuUseRate", it.get("mincpuuserate"));
                it.remove("mincpuuserate");
            }
            if (it.containsKey("minmemoryuserate") && it.get("minmemoryuserate") != null) {
                it.put("minMemoryUseRate", it.get("minmemoryuserate"));
                it.remove("minmemoryuserate");
            }
            if (it.containsKey("serverip") && it.get("serverip") != null) {
                it.put("serverIp", it.get("serverip"));
                it.remove("serverip");
            }
            if (it.containsKey("servername") && it.get("servername") != null) {
                it.put("serverName", it.get("servername"));
                it.remove("servername");
            }
        });
        return pageList;
    }

    /**
     * 服务器列表
     */
    @Override
    public PageList<MonitorServerVo> serverList(Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return monitorServerMapper.queryServerList(pageBounds);
    }

    /**
     * 名称是否重复
     */
    @Override
    public boolean isHasName(MonitorServer monitorServer) {
        Integer count;
        count = monitorServerMapper.getCountByName(monitorServer.getName(), monitorServer.getId());
        return count > 0;
    }

    @Override
    public void saveServer(MonitorServer monitorServer) {
        monitorServer.setCreateTime(new Date());
        monitorServer.setStatus(StatusEnum.STATUS2.code());//未知
        monitorServerMapper.saveServer(monitorServer);
        List<MonitorServerSubserver> services = monitorServer.getServices();
        Integer monitorServerId = monitorServer.getId();
        for (MonitorServerSubserver service : services) {
            service.setMonitorServerId(monitorServerId);
            monitorServerMapper.addSubServer(service);
        }
    }

    /**
     * ip是否重复
     */
    @Override
    public boolean isHasIp(MonitorServer monitorServer) {
        PageBounds pageBounds = new PageBounds(1, 1000);
        List<MonitorServerVo> monitorServerVos = monitorServerMapper.queryServerList(pageBounds);
        if (CollectionUtils.isEmpty(monitorServerVos)) {
            return false;
        }
        for (MonitorServerVo monitorServerVo : monitorServerVos) {
            String existsIp = IpVerify.getShortIPv6(monitorServerVo.getIp());
            String ip = IpVerify.getShortIPv6(monitorServer.getIp());
            if (StringUtils.equals(existsIp, ip)) {
                if (monitorServer.getId() == null) {
                    return true;
                }
                if (!Objects.equals(monitorServerVo.getId(), monitorServer.getId())) {
                    return true;
                }
            }
        }
        return false;

//        if (monitorServer.getId() == null) {//新增
//
//            count = monitorServerMapper.getCountByIp(IpVerify.getShortIPv6(monitorServer.getIp()), null);
//        } else {  //修改
//            count = monitorServerMapper.getCountByIp(monitorServer.getIp(), monitorServer.getId());
//        }
//        return count > 0;
    }

    /**
     * 根据id查询
     */
    @Override
    public MonitorServer getById(Integer id) {
        List<MonitorServerSubserver> monitorServerSubserverList = monitorServerMapper.getSubServersById(id);
        MonitorServer monitorServer = monitorServerMapper.getById(id);
        monitorServer.setServices(monitorServerSubserverList);
        return monitorServer;
    }

    /**
     * 修改服务器信息
     */
    @Override
    public void updateServer(MonitorServer monitorServer) {
        List<MonitorServerSubserver> services = monitorServer.getServices();
        Integer monitorServerId = monitorServer.getId();
        monitorServerMapper.deleteSubServer(monitorServerId);
        for (MonitorServerSubserver service : services) {
            service.setMonitorServerId(monitorServerId);
            monitorServerMapper.addSubServer(service);
        }

        monitorServerMapper.updateServer(monitorServer);
    }

    @Override
    public void deleteServer(Integer id) {
        monitorServerMapper.deleteServer(id);
        monitorServerMapper.deleteSubServer(id);
        //单独线程删除服务器相关采集数据和进程信息
        deleteMonitorData(id);
    }

    /**
     * 单独线程删除服务器相关采集数据和进程信息
     *
     * @param serverId
     */
    public void deleteMonitorData(Integer serverId) {
        TreadPoolUtil.getInstance().getExecutor().execute(() -> {
            monitorServerMapper.deleteProcess(serverId);
            monitorServerMapper.deleteData(serverId);
            monitorServerMapper.deleteDataDisk(serverId);
        });
    }

    @Override
    public Result<?> parameterCheck(MonitorServer monitorServer) {
        ResultCk result = CheckUtil.checkStringLength(monitorServer.getName(), 50);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.nameOfServer").concat(result.getMsg()));
        }
//		Boolean aBoolean = CheckUtil.checkName(monitorServer.getName());
//		if (!aBoolean){
//			return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("monitorServer.PETCSN"));
//		}
        result = CheckUtil.checkIp(monitorServer.getIp());
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.FAIL.code(), "IP".concat(result.getMsg()));
        }
        // 对用户名密码解密以验证其长度
        String userName = monitorServer.getUsername();
        userName = Sm2Utils.decryptKey(userName, Sm2Utils.privateKey, Sm2Utils.publicKey);
        result = CheckUtil.checkStringLength(userName, 50);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.ServerUsername").concat(result.getMsg()));
        }
//		Boolean aBoolean1 = CheckUtil.checkName(userName);
//		if (!aBoolean1){
//			return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("monitorServer.PETCSU"));
//		}

        String userPass = monitorServer.getUserPass();
        userPass = Sm2Utils.decryptKey(userPass, Sm2Utils.privateKey, Sm2Utils.publicKey);
        result = CheckUtil.checkStringLength(userPass, 30);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.ServerPassword").concat(result.getMsg()));
        }
//		Boolean aBoolean2 = CheckUtil.checkName(userPass);
//		if (!aBoolean2){
//			return new Result<>(MessageEnum.FAIL,"请输入正确的服务器密码");
//		}
        result = CheckUtil.checkNumber(monitorServer.getPort(), 10);
        if (!result.isSuccess()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.ServerPort").concat(result.getMsg()));
        }
//		result = CheckUtil.checkNumber(monitorServer.getIsPlatform(),1);
//		if(!result.isSuccess()){
//			return new Result<>(MessageEnum.FAIL.code(),"是否管理平台".concat(result.getMsg()));
//		}
        if (StringUtils.isNotEmpty(monitorServer.getRemark())) {
            result = CheckUtil.checkStringLength(monitorServer.getRemark(), 200);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("group.describe").concat(result.getMsg()));
            }
        }
        //验证服务器名称是否重复
        boolean isHasName = isHasName(monitorServer);
        if (isHasName) {
            return new Result<>(MessageEnum.NAME_REPEAT, localeMessage.getMessage("monitorServer.TSNIDPRI"));
        }
        //验证服务器ip是否重复
        boolean isHasIp = isHasIp(monitorServer);
        if (isHasIp) {
            return new Result<>(MessageEnum.NAME_REPEAT, localeMessage.getMessage("monitorServer.TSIIDPRI"));
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public List<Map<String, Object>> getPartitionStorage(String startTime, String endTime, Integer id) {
        // 处理时间格式
//		startTime+=" 00:00:00";
//		endTime+=" 23:59:59";
        List<Map<String, Object>> list = monitorServerMapper.getPartitionStorage(startTime, endTime, id);
        return list;
    }

    @Override
    public PageList<Map<String, Object>> getProcess(Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> page = monitorServerMapper.getProcess(pageBounds);
        return page;
    }

    @Override
    public Map<String, Object> getSeverUseRate(String startTime, String endTime, Integer id) throws ParseException {
        // 处理时间格式
//		startTime+=" 00:00:00";
//		endTime+=" 23:59:59";
        TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DELAYLOSE_TREND_TYPE, false);
        List<Map<String, Object>> list = new ArrayList<>();
        //1小时颗粒度，4正常颗粒度
        if (1 == level.ordinal()) {
            list = monitorServerMapper.getSeverUseRateHour(startTime, endTime, id);
        } else {
            list = monitorServerMapper.getSeverUseRate(startTime, endTime, id);
        }
        Map<String, Object> countRate = monitorServerMapper.getSeverCountRate(startTime, endTime, id);
        Map<String, Object> result = dealCpuAndMenData(list, countRate, startTime, endTime, level.ordinal());
        return result;
    }

    @Override
    public Map<String, Object> getProcessData(String startTime, String endTime, Integer id) throws ParseException {
        // 处理时间格式
//		startTime+=" 00:00:00";
//		endTime+=" 23:59:59";

        List<Map<String, Object>> list = monitorServerMapper.getProcessUseRate(startTime, endTime, id);
        Map<String, Object> countRate = monitorServerMapper.getProcessCountRate(startTime, endTime, id);
        Map<String, Object> result = dealCpuAndMenData(list, countRate, startTime, endTime, 4);
        return result;
    }

//    @Override
//    public Result<?> verifyServer(MonitorServer monitorServer) {
//        Session session = null;
//        try{
//            String password = monitorServer.getUserPass();
//            String userName = monitorServer.getUsername();
//            // 解密用户名和密码
//            userName = Sm2Utils.decryptKey(userName, Sm2Utils.privateKey, Sm2Utils.publicKey);
//            password = Sm2Utils.decryptKey(password, Sm2Utils.privateKey, Sm2Utils.publicKey);
//            // 如果连接失败，则更改状态，然后跳过
//            ShellUtil shell = new ShellUtil(monitorServer.getIp(), userName, password, monitorServer.getPort(), TIMEOUT);
//            session = shell.connect();
//            // 连接失败
//            if (session == null) {
//                return new Result<>(MessageEnum.FAIL.code(),localeMessage.getMessage("monitorServer.ServerContConnect"));
//            }else {// 服务器能够正确连接
//                List<MonitorServerSubserver> services = monitorServer.getServices();
//				// 没有添加服务名称、路径
//				if (services == null || services.isEmpty()){
//					return new Result<>(MessageEnum.SUCCESS.code(),localeMessage.getMessage("monitorServer.ServerConnect"));
//				}else {
//					List<String> errorMessages = new ArrayList<>(); // 保存错误信息
//					boolean allServicesValid = true; // 标记所有服务是否有效
//					// 判断当前服务器下的服务是否存在
//					for (MonitorServerSubserver service : services) {
//						String servicePath = service.getServicePath();
//						String serviceName = service.getServiceName();
//						String cmd = "ps -ef|grep -E 'java|mysql|clickhouse|Probe|kafka'| awk '{print \" \"$2\" \" $8\" \"$9\" \"$10\" \"$11\" \"$12\" \"$13\" \"$14\" \"$15\" \"$16\" \"$17\" \"$18\" \"$19\" \"}'";
//						// 执行命令获取进程信息
//						String result = String.valueOf(shell.execCommand(session,cmd).getData());
//						if (result != null && !result.isEmpty()) {
//							if (!result.contains(serviceName)){
//								allServicesValid = false;
//								return new Result<>(MessageEnum.FAIL.code(),localeMessage.getMessage("服务不存在"));
//							}
////							// 按行分割结果
//							String[] lines = result.split("\\r?\\n");
//							boolean servicePathMatched = false; // 标记服务路径是否匹配
//							for (String line : lines) {
//								if (line.contains(serviceName)){
//									// 按空格分割行，获取PID和服务路径
//									String[] parts = line.split("\\s+");
//									if (parts.length >= 2) {
//										String pid = parts[1];
//										// 根据pid获取服务路径
//										String getPathByPidCmd = "ls -l /proc/" + pid;
//										String pathInfo = String.valueOf(shell.execCommand(session,getPathByPidCmd).getData());
//										if (pathInfo.contains(servicePath)) {
//											servicePathMatched = true;
//											break; // 匹配成功，跳出循环
//										}
//									}
//								}
//							}
//							if (!servicePathMatched) {
//								allServicesValid = false;
//								errorMessages.add(serviceName + " " + localeMessage.getMessage("服务对应的路径不正确"));
//							}
//						}
//					}
//				}
//            }
//
//        } catch (Exception e) {
//            throw new RuntimeException(e);
//        }finally { // 在适当的地方关闭session
//			if (session != null) {
//				session.disconnect();
//			}
//		}
//        return null;
//    }

    @Override
    public Result<?> verifyServer(MonitorServer monitorServer) {
        ClientSession session = null;
        SshClient client = null;
        try {
            String password = monitorServer.getUserPass();
            String userName = monitorServer.getUsername();
            // 解密用户名和密码
            userName = Sm2Utils.decryptKey(userName, Sm2Utils.privateKey, Sm2Utils.publicKey);
            password = Sm2Utils.decryptKey(password, Sm2Utils.privateKey, Sm2Utils.publicKey);
            // 如果连接失败，则更改状态，然后跳过
            ShellUtil shell = new ShellUtil(monitorServer.getIp(), userName, password, monitorServer.getPort(), TIMEOUT);
            client = shell.getClient();
            session = shell.connect(client);
//			session = shell.connect();
            // 连接失败
            if (session == null) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.ServerContConnect"));
            } else { // 服务器能够正确连接
                List<MonitorServerSubserver> services = monitorServer.getServices();
                // 没有添加服务名称、路径
                if (services == null || services.isEmpty()) {
                    return new Result<>(MessageEnum.SUCCESS.code(), localeMessage.getMessage("monitorServer.ServerConnect"));
                } else {
                    List<String> errorMessages = new ArrayList<>(); // 保存错误信息
                    boolean allServicesValid = true; // 标记所有服务是否有效
                    String pathInfo = null;
                    // 判断当前服务器下的服务是否存在
                    for (MonitorServerSubserver service : services) {
                        String servicePath = service.getServicePath();
                        String serviceName = service.getServiceName();
                        String cmd = "ps -ef|grep -E 'java|mysql|clickhouse|Probe|kafka'| awk '{print \" \"$2\" \" $8\" \"$9\" \"$10\" \"$11\" \"$12\" \"$13\" \"$14\" \"$15\" \"$16\" \"$17\" \"$18\" \"$19\" \"}'";
                        // 执行命令获取进程信息
                        String result = String.valueOf(shell.execCommand(session, cmd).getData());
                        if (result != null && !result.isEmpty()) {
                            if (!result.contains(serviceName)) {
                                allServicesValid = false;
                                errorMessages.add(localeMessage.getMessage("monitorServer.ServerPath") + serviceName + " " + localeMessage.getMessage("monitorServer.ServerNotExist"));
                            } else {
                                // 按行分割结果
                                String[] lines = result.split("\\r?\\n");
                                boolean servicePathMatched = false; // 标记服务路径是否匹配
                                for (String line : lines) {
                                    if (line.contains(serviceName)) {
                                        // 按空格分割行，获取PID和服务路径
                                        String[] parts = line.split("\\s+");
                                        if (parts.length >= 2) {
                                            String pid = parts[1];
                                            // 根据pid获取服务路径
//											String getPathByPidCmd = "ls -l /proc/" + pid;
                                            String getPathByPidCmd = "readlink -e /proc/" + pid + "/cwd";
                                            pathInfo = String.valueOf(shell.execCommand(session, getPathByPidCmd).getData());
                                            if (pathInfo.trim().equals(servicePath)
                                                    // 允许匹配输入的路径最后为/时，算匹配
                                                    || pathInfo.trim().equals(servicePath.substring(0, servicePath.length() - 1))) {
                                                servicePathMatched = true;
                                                break; // 匹配成功，跳出循环
                                            }
                                        }
                                    }
                                }
                                if (!servicePathMatched) {
                                    allServicesValid = false;
//									errorMessages.add(serviceName + " " + localeMessage.getMessage("monitorServer.ServerPathFail"));
                                    errorMessages.add(serviceName + localeMessage.getMessage("monitorServer.ServerPathFail") + " " + pathInfo);
                                }
                            }
                        } else {
                            allServicesValid = false;
                            errorMessages.add(localeMessage.getMessage("monitorServer.ServerPath") + serviceName + localeMessage.getMessage("monitorServer.ServerNotExist"));
                        }
                    }
                    if (allServicesValid) {
                        return new Result<>(MessageEnum.SUCCESS.code(), localeMessage.getMessage("monitorServer.ServerConnect"));
                    } else {
                        return new Result<>(MessageEnum.FAIL.code(), errorMessages);
                    }
                }
            }
        } catch (Exception e) {
            logger.error("连接错误 error=>", e);
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("monitorServer.ServerContConnect"));
        } finally { // 在适当的地方关闭session
            if (session != null) {
                session.close(false);
            }
            if (client != null) {
                try {
                    client.close();
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
        }
    }


    private Map<String, Object> dealCpuAndMenData(List<Map<String, Object>> dataList, Map<String, Object> countRate,
                                                  String startTime, String endTime, Integer type) throws ParseException {
        Map<String, Object> result = new HashMap<>(12);
        List<String> list = new ArrayList<>();
        if (1 == type) {
            list = getHourList(startTime, endTime);
        } else {
            list = getMinutesList(startTime, endTime);
        }
        List<String> cpuRate = new ArrayList<>();
        List<String> menRate = new ArrayList<>();
        for (String time : list) {
            if (dataList != null && dataList.size() > 0) {
                boolean flag = false;
                for (Map<String, Object> map : dataList) {
                    String ts = map.get("createTs").toString();
                    if (time.equals(ts)) {
                        flag = true;
                        cpuRate.add(map.get("cpuUseRate") == null ? null : map.get("cpuUseRate").toString());
                        menRate.add(map.get("memoryUseRate") == null ? null : map.get("memoryUseRate").toString());
                    }
                }
                if (!flag) {
                    cpuRate.add(null);
                    menRate.add(null);
                }
            } else {
                cpuRate.add(null);
                menRate.add(null);
            }
        }
        // 补齐时间点
        list.add(endTime);
        cpuRate.add(null);
        menRate.add(null);
        result.put("times", list);
        result.put("cpus", cpuRate);
        result.put("mens", menRate);
        Map<String, Object> cpuMap = new HashMap<>(12);
        Map<String, Object> menMap = new HashMap<>(12);
        // 获取最大最小平均数据
        if (countRate != null && !countRate.isEmpty()) {
            cpuMap.put("avg", dealFloat(countRate.get("cpuAvg")));
            cpuMap.put("max", dealFloat(countRate.get("cpuMax")));
            cpuMap.put("min", dealFloat(countRate.get("cpuMin")));
            menMap.put("avg", dealFloat(countRate.get("memAvg")));
            menMap.put("max", dealFloat(countRate.get("memMax")));
            menMap.put("min", dealFloat(countRate.get("memMin")));
        }
        result.put("cpuRate", cpuMap);
        result.put("menRate", menMap);
        return result;
    }

    private List<String> getMinutesList(String startTime, String endTime) throws ParseException {
        SimpleDateFormat ft = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        Calendar start = Calendar.getInstance();
        start.setTime(ft.parse(startTime));
        Calendar end = Calendar.getInstance();
        end.setTime(ft.parse(endTime));
        List<String> list = new ArrayList<String>();
        for (; start.compareTo(end) < 0; start.add(Calendar.MINUTE, ComConstants.CALENDAR_MINUTE)) {
//		list.add(startTime);
            list.add(ft.format(start.getTime()));
        }
        return list;
    }

    private List<String> getHourList(String startTime, String endTime) throws ParseException {
        List<String> list = DateUtil.getDateTimeList(startTime, endTime, 3, 1);
        return list;
    }

    private String dealFloat(Object obj) {
        if (obj == null) {
            return null;
        }
        DecimalFormat ft = new DecimalFormat(ComConstants.ZERO);
        String num = ft.format(obj);
        if (ComConstants.ZERO.equals(num)) {
            return "0";
        }
        return num;
    }

}
