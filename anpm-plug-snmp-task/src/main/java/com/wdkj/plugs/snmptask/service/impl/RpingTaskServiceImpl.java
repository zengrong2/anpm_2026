package com.wdkj.plugs.snmptask.service.impl;

import cn.hutool.core.collection.ListUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.impl.OrgQueryServiceImpl;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.model.vo.VRingVo;
import com.wdkj.plugs.snmptask.dao.IRpingTaskDao;
import com.wdkj.plugs.snmptask.service.IRpingOperatorMessageService;
import com.wdkj.plugs.snmptask.service.IRpingTaskService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.RpingErrorInfoEnum;
import com.wdkj.plugs.utils.enu.RpingTaskStatusEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.string.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestTemplate;

import javax.annotation.Resource;
import javax.servlet.http.HttpServletResponse;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * description:rping任务
 **/

@Service
@Transactional(rollbackFor = Exception.class)
public class RpingTaskServiceImpl implements IRpingTaskService {

	@Autowired
    private IRpingTaskDao rpingTaskDao;
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private IRpingOperatorMessageService operatorMessageService;

    @Resource
    OrgQueryServiceImpl orgQueryService;


    private static Logger logger = LoggerFactory.getLogger(RpingTaskServiceImpl.class);

    public static final int FIGURE_10 = 10;

    public static final int FIGURE_100 = 100;

    public static final int FIGURE_1000 = 1000;

    public static final int FIGURE_10000 = 10000;

    private static Map<String, JSONObject> frequencyCache = null;

    public static final String NUM_PATTERN ="\\d{4}$";



    @Resource
    private RestTemplate restTemplate;

    @Value("${spring.kafka.topic.deleteDevName:SNMP4_Web_Console_Notice}")
    private String topic;

    @Value("${anpm.service.testserverip:https://127.0.0.1:2021}")
    private String testserverip;

    /**
     * 初始化拨测周期缓存
     */
    private void initializeFrequencyCache() {
        List<JSONObject> frequencys = this.getTaskFrequency();
        if (frequencys == null || frequencys.isEmpty()) {
            throw new IllegalStateException("拨测频率配置为空或未初始化");
        }
        frequencyCache = new HashMap<>();
        for (JSONObject jsonObject : frequencys) {
            frequencyCache.put(jsonObject.getString("lable"), jsonObject);
        }
    }

    @Override
    public PageList<VRingVo> queryRpingTasklist(RpingQuery rpingQuery, User user) {

        PageList<VRingVo> list = rpingTaskDao.queryRpingTasklist(rpingQuery, new PageBounds(rpingQuery.getPageNo(), rpingQuery.getPageSize()));
         //处理返回异常信息
        for (VRingVo vo : list) {
             if (vo.getTaskState() == RpingTaskStatusEnum.ENABLE.code()) {
                 //优先判断采集器离线
                 if (vo.getSgStatus() == 2){
                    vo.setErrorInfo(localeMessage.getMessage("rping.gether.offline"));
                 }else {
                     if (vo.getErrorStatus() != null  && vo.getErrorStatus()  > 0 ) {
                         if (vo.getErrorStatus() == RpingErrorInfoEnum.DUPLICATE_WITH_SNMP_RELAY.code() && StringUtils.isNotEmpty(vo.getRepeatSnmpNo())){
                             vo.setErrorInfo(RpingErrorInfoEnum.lable(vo.getErrorStatus())+":"+vo.getRepeatSnmpNo());
                         }else {
                             vo.setErrorInfo(RpingErrorInfoEnum.lable(vo.getErrorStatus()));
                         }
                     }
                 }
            }

            // 处理设备名称
            String sysname = vo.getSysName();
            String deviceName = vo.getDeviceName();
            if (StringUtils.isNotEmpty(deviceName) && StringUtils.isNotEmpty(sysname)) {
                // 采集名称（设备名称）
                vo.setDeviceName(deviceName + "(" + sysname + ")");
            } else if (StringUtils.isNotEmpty(deviceName)) {
                // 只有采集名称
                vo.setDeviceName(deviceName + "(--)");
            } else if (StringUtils.isNotEmpty(sysname)) {
                // 只有设备名称
                vo.setDeviceName("--(" + sysname + ")");
            } else {
                vo.setDeviceName( "--");
            }
        }
        return list;
    }

    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    @Override
    public List<JSONObject> getTaskFrequency() {
        List<JSONObject> frequencys = rpingTaskDao.getDict("rping_task_frequency");
        frequencys.stream().forEach(f -> {
            String remarks = f.getString("remarks");
            f.put("value", f.getInteger("value"));
            JSONObject remarkJSON = JSON.parseObject(remarks);
            f.put("option", remarkJSON);
        });
        return frequencys;
    }

    @Override
    public Integer queryDeviceRpingLimitNum() {
        return rpingTaskDao.queryDeviceRpingLimitNum();
    }

    @Override
    public Integer queryDeviceRpingNum(Integer deviceId) {
        return rpingTaskDao.queryDeviceRpingNumById(deviceId);
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public  int saveOrUpdateRpingTask(RpingTask rpingTask) {

        rpingTask.setLocalIp(IpVerify.getShortIPv6(rpingTask.getShowLocalIp()));
        rpingTask.setPeerIp(IpVerify.getShortIPv6(rpingTask.getShowPeerIp()));

        if (rpingTask.getTaskId() == null) {
            rpingTask.setTaskCode(this.getTaskCode());
            rpingTask.setTaskState(RpingTaskStatusEnum.ENABLE.code());
            rpingTask.setCreateTime(LocalDateTime.now());

            return rpingTaskDao.insertRpingTask(rpingTask);
        } else {
            //如果本对端地址变更需要修改，相关联功能逻辑  暂不实现本对端地址修改

            return rpingTaskDao.updateRpingTaskById(rpingTask);
        }
    }

    @Override
    public List<VRingCmd> queryRpingCmd(RpingQuery rpingQuery) {
        return rpingTaskDao.queryRpingCmd(rpingQuery);
    }

    @Override
    public RpingTask queryRpingTaskById(Integer taskId) {
        return rpingTaskDao.queryRpingTaskById(taskId);
    }

    @Override
    public List<String> queryDeviceIpList(Integer deviceId) {
        Set<String> devIpList = new LinkedHashSet<>();
        List<String>  devIps = rpingTaskDao.queryDeviceIpList(deviceId);
        if (devIps != null) {
            for (String devIp : devIps) {
                devIpList.addAll(Arrays.asList(devIp.split(";")));
            }
        }
        return new ArrayList<>(devIpList);
    }

    @Override
    public int checkUnique(RpingTask rpingTask) {

        rpingTask.setLocalIp(IpVerify.getShortIPv6(rpingTask.getShowLocalIp()));
        rpingTask.setPeerIp(IpVerify.getShortIPv6(rpingTask.getShowPeerIp()));
        return rpingTaskDao.checkUnique(rpingTask);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delRpingTask(String ids) {
        logger.error("删除Rping任务的id：{}", ids);
        try {
            String[] idArray = ids.split(",");
            List<Integer> rpTaskIdList = new ArrayList<>();
            for (String id : idArray) {
                if (StringUtils.isNotBlank(id)) {
                    rpTaskIdList.add(Integer.parseInt(id.trim()));
                }
            }
            //获取中继信息，rping生成的中继
            List<Integer> snmpRepeatIdList =  rpingTaskDao.querySnmpRepeatIdList(rpTaskIdList);
            List<Integer> rpingIdList =  rpingTaskDao.queryTaskIdList(rpTaskIdList);

            // 当前中继有专线关联，不能直接删除
            if (snmpRepeatIdList != null && snmpRepeatIdList.size() > 0){
                int count = rpingTaskDao.selectSpecialDataAllByRepeatIds(snmpRepeatIdList);
                if (count > 0) {
                    throw new Exception(localeMessage.getMessage("rping.delete.DedicatedLine"));
                }
            }

            // 1. 更新ripng删除中状态
            rpingTaskDao.updateRpingTaskState(rpTaskIdList, RpingTaskStatusEnum.IS_DELETE.code());

            //找出没有中继的ripng任务
            List<Integer> rpTaskIdListNoRepeat = new ArrayList<>();
            if (rpingIdList != null && rpingIdList.size() > 0){
                for (Integer id : rpTaskIdList) {
                    if (!rpingIdList.contains(id)) {
                        rpTaskIdListNoRepeat.add(id);
                    }
                }
            }

            if (snmpRepeatIdList != null && snmpRepeatIdList.size() > 0) {
                // 2. 中继信息删除
                rpingTaskDao.updateSnmpRepeatState(snmpRepeatIdList,3);

                // 3. 中继对应的故障/事件自动结束并删除
                List<OperatorMessage> operatorMessages = new LinkedList<>();
                for (Integer sId : snmpRepeatIdList) {
                    OperatorMessage operatorMessage = operatorMessageService.saveDeleteMessage(sId, 1);
                    operatorMessages.add(operatorMessage);
                    logger.error("删除Rping任务，通知核心对中继的故障/事件自动结束并删除，repeatId：{}", sId);
                }
                rpingTaskDao.batchInsertOperatorMessage(operatorMessages);

                // 4. 中继信息关联的推送信息中对应的规则删除，通知kafka删除中继并且更新rping任务状态删除中->删除
                for (Integer sId : snmpRepeatIdList) {

                    //删除消息配置任务信息
                    List<Map<String, String>> taskIdsList = rpingTaskDao.getMsgConfigCon(String.valueOf(sId));
                    if (taskIdsList != null && taskIdsList.size() > 0) {
                        for (Map<String, String> map : taskIdsList) {
                            String taskIds = map.get("snmpTaskIds");
                            if (StringUtils.isNotBlank(taskIds)) {
                                List<String> idsList = ListUtil.toList(taskIds.split(","));
                                idsList.remove(String.valueOf(sId));
                                String idStr = String.valueOf(map.get("id"));
                                if (StringUtils.isNotBlank(idStr)) {
                                    if (CollectionUtils.isEmpty(idsList)) {
                                        rpingTaskDao.deleteMsgConById(Integer.parseInt(idStr));
                                    } else {
                                        rpingTaskDao.updateMsgConById(Integer.parseInt(idStr),StringUtils.join(idsList, ","));
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. 专线关联中继的标识清空
                rpingTaskDao.updateSpecialBysnmpIds(snmpRepeatIdList);
                // 6. 物理拓扑线路匹配中继清空
                rpingTaskDao.deletePhyLinkData(snmpRepeatIdList);
            }
             //7. 更新ripng已删除状态（没有对应中继的任务自己处理）
            if (rpTaskIdListNoRepeat != null && rpTaskIdListNoRepeat.size() > 0){
                rpingTaskDao.updateRpingTaskState(rpTaskIdList, RpingTaskStatusEnum.DELETED.code());
            }

        } catch (Exception e) {
            logger.error("删除Rping任务失败，ids: {}", ids, e);

            throw new RuntimeException(org.apache.commons.lang3.StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : "删除Rping任务失败", e);
        }

    }




    @Transactional(rollbackFor = Exception.class)
    @Override
    public void pauseRpingTask(String ids) {

        try {
            String[] idArray = ids.split(",");
            List<Integer> rpTaskIdList = new ArrayList<>();
            for (String id : idArray) {
                if (StringUtils.isNotBlank(id)) {
                    rpTaskIdList.add(Integer.parseInt(id.trim()));
                }
            }
            //获取中继信息，rping生成的中继
            List<Integer> snmpRepeatIdList =  rpingTaskDao.querySnmpRepeatIdList(rpTaskIdList);
            if (snmpRepeatIdList != null && snmpRepeatIdList.size() > 0) {
                //中继暂停，核心会根据中继状态处理历史故障和事件立即结束
                rpingTaskDao.updateSnmpRepeatState(snmpRepeatIdList,2);
                //关联的专线暂停
                rpingTaskDao.updateSpecialState(snmpRepeatIdList,2);
            }
            for (Integer rpTaskId : rpTaskIdList){
                logger.error("Rping任务暂停，通知kafka， rpTaskId：{}", rpTaskId);
                sendKafkaMessage(rpTaskId, RpingTaskStatusEnum.PAUSED.code());
            }
            //rping任务暂停
            rpingTaskDao.updateRpingTaskState(rpTaskIdList, RpingTaskStatusEnum.PAUSED.code());

        } catch (Exception e) {
            logger.error("暂停Rping任务失败，ids: {}", ids, e);
            throw new RuntimeException("暂停Rping任务失败", e);
        }

    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void startRpingTask(String ids) {

        try {
            String[] idArray = ids.split(",");
            List<Integer> rpTaskIdList = new ArrayList<>();
            for (String id : idArray) {
                if (StringUtils.isNotBlank(id)) {
                    rpTaskIdList.add(Integer.parseInt(id.trim()));
                }
            }
            //获取中继信息，rping生成的中继
            List<Integer> snmpRepeatIdList =  rpingTaskDao.querySnmpRepeatIdList(rpTaskIdList);
            if (snmpRepeatIdList != null && snmpRepeatIdList.size() > 0) {
                //中继启动
                rpingTaskDao.updateSnmpRepeatState(snmpRepeatIdList,1);
                //关联的专线启动
                rpingTaskDao.updateSpecialState(snmpRepeatIdList,1);
            }

            for (Integer rpTaskId : rpTaskIdList){
                logger.error("Rping任务启动，通知kafka， rpTaskId：{}", rpTaskId);
                sendKafkaMessage(rpTaskId, RpingTaskStatusEnum.ENABLE.code());
            }
            //rping任务启动
            rpingTaskDao.updateRpingTaskState(rpTaskIdList, RpingTaskStatusEnum.ENABLE.code());
        } catch (Exception e) {
            logger.error("启动Rping任务失败，ids: {}", ids, e);
            throw new RuntimeException("启动Rping任务失败", e);
        }
    }

    public synchronized  String getTaskCode() {
        String taskCode = "";
        do {
            String yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
            String  maxCode = rpingTaskDao.queryMaxId();
            Integer maxId = null;
            if (maxCode != null && !maxCode.isEmpty()) {
                // 找到最后一个非数字字符后的所有数字
                Pattern pattern = Pattern.compile(NUM_PATTERN);
                Matcher matcher = pattern.matcher(maxCode);
                if (matcher.find()) {
                    String numberStr = matcher.group();
                    // 直接转换为整数，会自动去掉前导0
                    maxId = Integer.parseInt(numberStr);
                }
            }

            String code = "";
            if (maxId == null) {
                code = "0001";
            } else {
                maxId = maxId + 1;
                if (maxId < FIGURE_10) {
                    code = "000" + maxId;
                } else if (maxId < FIGURE_100) {
                    code = "00" + maxId;
                } else if (maxId < FIGURE_1000) {
                    code = "0" + maxId;
                } else if (maxId < FIGURE_10000) {
                    code = "" + maxId;
                } else {
                    code = "" + maxId;
                }
            }
            taskCode ="RP"+yearMonthDay + code;
            int exists = rpingTaskDao.queryTaskCodeIsExists(taskCode);
            if (exists <= 0) {
                break;
            }
            logger.error("生成rping编码:{},重复,重新生成", taskCode);
            try {
                Thread.sleep(1000);
            } catch (Exception e) {
                logger.error("生成rping编码，休眠1秒");
            }
        } while (true);
        return taskCode;
    }



    public void sendKafkaMessage(Integer rpingTaskId, Integer optVal) {
        int count = 5;
        boolean success = false;
        try {
            do {
                //optVal=2表示暂停，optVal=1表示暂停的启动
                int kafkaSuc = kafkaCode(rpingTaskId,optVal);
                if (kafkaSuc == MessageEnum.SUCCESS_ACTION.code()) {
                    success = true;
                    break;
                }
                count--;
            } while (count > 0);
        } catch (Exception e) {
            logger.error("向雷巡发送kafka信息，失败");
        }
        if (!success) {
            logger.error("向雷巡发送kafka信息，失败");
            throw new ParamException(localeMessage.getMessage("common.operationFailed"));
        }
    }

    /**
     * 根据中继id发送kafka消息
     *
     * @return
     */
    private int kafkaCode(Integer rpingTaskId, Integer optVal) {
        MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
        Map<String, Object> param = new HashMap<>(12);
        param.put("id", rpingTaskId);
        param.put("type", 6);
        param.put("create_ts", DateUtil.getNowTime());
        param.put("value", optVal);
        paramMap.add("topic", topic);
        paramMap.add("queryParam", param);
        ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
        if (entity == null || entity.getBody() == null) {
            return 0;
        }
        return entity.getBody().getCode();
    }

}
