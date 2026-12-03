package com.wdkj.plugs.messageconfig.service.impl;

import com.alibaba.fastjson.JSON;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.impl.UserQueryServiceImpl;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.messageconfig.dao.mysql.IMessageConfigDao;
import com.wdkj.plugs.messageconfig.service.IMessageConfigService;
import com.wdkj.plugs.model.po.DialTaskTime;
import com.wdkj.plugs.model.po.MessageConfig;
import com.wdkj.plugs.model.po.MessageConfigCondition;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.PushTypeEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @ClassName PathTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class MessageConfigServiceImpl implements IMessageConfigService {
    @Autowired
    private LocaleMessage localeMessage;
    @Autowired
    private IMessageConfigDao messageConfigDao;
    @Autowired
    private UserQueryServiceImpl userQueryService;
    @Autowired
    private IMessageConfigService messageConfigService;

    @Override
    public void addMessageConfig(MessageConfig messageConfig, String condition) throws Exception {

        //校验MessageConfig
        validatedMessageConfig(messageConfig);

        //save
        messageConfigDao.addMessageConfig(messageConfig);
        //保存执行时间段
        this.saveMessageConfigPushTime(messageConfig);
        if (StringUtils.isNotEmpty(condition)) {

            if (JsonUtils.isJSON2(condition)) {
                //正确格式
                List<MessageConfigCondition> conditionList = JsonUtils.jsonToList(condition, MessageConfigCondition.class);

                //数据校验
                messageConfigService.validatedCondition(conditionList);

                for (MessageConfigCondition configCondition : conditionList) {
                    configCondition.setConfigId(messageConfig.getId());
                }
                messageConfigDao.addMessageCondition(conditionList);
            } else {
                //错误格式
                throw new ServiceException(localeMessage.getMessage("messageConfig.PECC"));
            }
        }
    }

    private void saveMessageConfigPushTime(MessageConfig messageConfig) throws ServiceException {
        List<String> timeList = messageConfig.getTimeList();
        if (Objects.isNull(timeList)) {
            return;
        }
        for (String taskTime : timeList) {
            String[] time = taskTime.split("-");
            DialTaskTime dialTaskTime = new DialTaskTime();
            dialTaskTime.setDialConfigId(messageConfig.getId());
            dialTaskTime.setStartTime(time[0]);
            dialTaskTime.setEndTime(time[1]);
            messageConfigDao.saveMessageConfigPushTime(dialTaskTime);
        }
    }

    private void validatedMessageConfig(MessageConfig messageConfig) throws Exception {
        if (StringUtils.isBlank(messageConfig.getPushType())) {
            throw new ServiceException(localeMessage.getMessage("model.PETPM"));
        }
        if (StringUtils.isNotBlank(messageConfig.getPushType())) {
            String pushType = messageConfig.getPushType();
            String[] pushTypeSplit = pushType.split(",");
            for (String str : pushTypeSplit) {
                if (!String.valueOf(PushTypeEnum.EMAIL.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.NOTE.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.DD.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.VOICE.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.ENTERPRISE_WECHAT.code()).equals(str)) {
                    throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPM"));
                }
            }
        }
        //重复提醒推送方式
        if (StringUtils.isNotBlank(messageConfig.getRepeatPushType())) {
            String repeatPushType = messageConfig.getRepeatPushType();
            String[] repeatPushTypeSplit = repeatPushType.split(",");
            for (String str : repeatPushTypeSplit) {
                if (!String.valueOf(PushTypeEnum.EMAIL.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.NOTE.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.DD.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.VOICE.code()).equals(str) &&
                        !String.valueOf(PushTypeEnum.ENTERPRISE_WECHAT.code()).equals(str)) {
                    throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPM"));
                }
            }
        }
        // 推送时间
        List<String> timeList = messageConfig.getTimeList();
        if (!CollectionUtils.isEmpty(timeList)) {
            if (timeList.size() > FIGURE_10) {
                throw new ServiceException(localeMessage.getMessage("netDiscover.O0IAFTTP"));
            }
            List<Integer[]> repeatValue = new LinkedList<>();
            try {
                for (String time : timeList) {
                    if (StringUtils.isBlank(time)) {
                        throw new ServiceException(localeMessage.getMessage("netDiscover.PETCTP"));
                    }
                    String[] times = time.split("-");
                    if (times.length != 2) {
                        throw new ServiceException(localeMessage.getMessage("netDiscover.PETCTP"));
                    }

                    Integer startTime = Integer.valueOf(times[0]);
                    Integer endTime = Integer.valueOf(times[1]);

                    repeatValue.add(new Integer[]{startTime, endTime});
                }

                int size = repeatValue.size();
                if (size > 1) {
                    boolean timesFlag = false;
                    for (int i = 0; i < size - 1; i++) {
                        Integer[] tempI = repeatValue.get(i);
                        for (int j = i + 1; j < size; j++) {
                            if ((repeatValue.get(j)[1] <= tempI[0] || repeatValue.get(j)[0] >= tempI[1])) {
                                timesFlag = true;
                            } else {
                                timesFlag = false;
                                break;
                            }
                        }
                        if (!timesFlag) {
                            break;
                        }
                    }
                    if (!timesFlag) {
                        throw new ServiceException(localeMessage.getMessage("netDiscover.PETCTP"));
                    }
                }
            } catch (Exception e) {
                throw new ServiceException(localeMessage.getMessage("netDiscover.PETCTP"));
            }
        }

        Date startTime = null;
        if (Objects.isNull(messageConfig.getStartDate())) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCST"));
        }
        String startTimeStr = String.valueOf(messageConfig.getStartDate());
        if (startTimeStr.length() != FIGURE_8) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCST"));
        }
        try {
            startTime = DateUtil.formatTime(String.valueOf(messageConfig.getStartDate()), "yyyyMMdd");
        } catch (Exception e) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCST"));
        }

        if (startTime == null) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCST"));
        }

        Date endTime = null;
        if (Objects.isNull(messageConfig.getEndDate())) {
            throw new ServiceException(localeMessage.getMessage("model.PETCET"));
        }
        String endTimeStr = String.valueOf(messageConfig.getEndDate());
        if (endTimeStr.length() != FIGURE_8) {
            throw new ServiceException(localeMessage.getMessage("model.PETCET"));
        }
        try {
            endTime = DateUtil.formatTime(String.valueOf(messageConfig.getEndDate()), "yyyyMMdd");
        } catch (Exception e) {
            throw new ServiceException(localeMessage.getMessage("model.PETCET"));
        }

        if (endTime == null) {
            throw new ServiceException(localeMessage.getMessage("model.PETCET"));
        }

        if (startTime == null && endTime != null) {
            throw new ServiceException(localeMessage.getMessage("backup.PETCST"));
        }

        if (startTime != null && endTime == null) {
            throw new ServiceException(localeMessage.getMessage("model.PETCET"));
        }

        if (startTime != null && endTime != null) {
            if (startTime.compareTo(endTime) > 0) {
                throw new ServiceException(localeMessage.getMessage("probeTask.TETCBGTTST"));
            }
        }

        Integer isWeek = messageConfig.getIsWeek();
        if (Objects.nonNull(isWeek)) {
            if (isWeek < 0 || isWeek > 1) {
                throw new ServiceException(localeMessage.getMessage("netDiscover.PETCRP"));
            }
            if (isWeek == 1 && StringUtils.isBlank(messageConfig.getWeek())) {
                throw new ServiceException(localeMessage.getMessage("probeTask.PETRP"));
            }
            if (isWeek == 0 && StringUtils.isNotBlank(messageConfig.getWeek())) {
                throw new ServiceException(localeMessage.getMessage("probeTask.PEWTIARP"));
            }
        }

        if (StringUtils.isNotBlank(messageConfig.getWeek())) {
            String[] weeks = messageConfig.getWeek().split(",");
            if (weeks.length > FIGURE_7) {
                throw new ServiceException(localeMessage.getMessage("netDiscover.PETCRP"));
            }
            try {
                int wk = -1;
                for (String week : weeks) {
                    wk = Integer.valueOf(week);
                    if (wk <= 0 || wk > 7) {
                        throw new ServiceException(localeMessage.getMessage("netDiscover.PETCRP"));
                    }
                }
            } catch (Exception e) {
                throw new ServiceException(localeMessage.getMessage("netDiscover.PETCRP"));
            }
        }

    }


    @Override
    public void validatedCondition(List<MessageConfigCondition> conditionList) throws Exception {

        if (conditionList.size() > FIGURE_10) {
            throw new ServiceException(localeMessage.getMessage("messageConfig.O1CAATBE"));
        }

        //比较是否存在重复数据
        Set<String> set = new HashSet<>();
        for (MessageConfigCondition condition : conditionList) {
            String jsonData = JSON.toJSONString(condition);
            set.add(jsonData);
        }

        if (set.size() != conditionList.size()) {
            throw new ServiceException(localeMessage.getMessage("messageConfig.TSCAE"));
        }

        for (MessageConfigCondition condition : conditionList) {
//          condition转换为json后 会有花括号和逗号  不能用特殊字符串判断
//            Boolean aBoolean = CheckUtil.checkName(JSON.toJSONString(condition));
//            if(!aBoolean){
//                throw new ServiceException("请输入正确的条件");
//            }

            Integer type = condition.getType();
            if (conditionList.size() - 1 != conditionList.indexOf(condition)) {
                //不是最后一条数据，则method的方式只能是and
                if (condition.getMethod() == 2) {
                    throw new ServiceException(localeMessage.getMessage("messageConfig.TCMOCOBATE"));
                }
            }

            //请求方式一起校验
            Boolean legal = isLegal(condition.getMethod().toString(), BaseConstant.ONE_TWO);
            if (!legal) {
                throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPM"));
            }

            switch (type) {
                case 1:
                    validatedCompare(condition);
                    validatedAlarmType(condition.getAlarmType());
                    positiveInteger(condition.getGroupIds(), localeMessage.getMessage("messageConfig.PECC"));
                    break;
                case 2:
                    validatedCompare(condition);
                    validatedAlarmType(condition.getAlarmType());
                    Boolean maintainLevel = isLegal(condition.getMaintainLevel().toString(), BaseConstant.ONE_THREE);
                    if (!maintainLevel) {
                        throw new ServiceException(localeMessage.getMessage("messageConfig.PECC"));
                    }
                    break;
                case 3:
                    validatedCompare(condition);
                    validatedAlarmType(condition.getAlarmType());
                    positiveInteger(condition.getProbeTaskIds(), localeMessage.getMessage("messageConfig.PECC"));
                    break;
                case 4:
                    validatedCompare(condition);
                    validatedAlarmType(condition.getAlarmType());
                    positiveInteger(condition.getSnmpTaskIds(), localeMessage.getMessage("messageConfig.PECC"));
                    break;
                case 5:
                    break;
                case 9:
                    break;
                case 10:
                    break;
                case 11:
                    if (StringUtils.isNotBlank(condition.getSnmpDevInfoIds())) {
                        String snmpDevInfoIds[] = condition.getSnmpDevInfoIds().split(",");
                        if (snmpDevInfoIds.length > 100) {
                            throw new ServiceException(localeMessage.getMessage("messageConfig.TCCSUT1I"));
                        }
                    }
                    validatedCompare(condition);
//                        validatedAlarmType(condition.getAlarmType());
                    positiveInteger(condition.getSnmpDevInfoIds(), localeMessage.getMessage("messageConfig.PECC"));
                    break;
                case 12:
                    break;
                case 13:
                    break;
                case 15:
                    validatedCompare(condition);
                    validatedAlarmType(condition.getAlarmType());
                    positiveInteger(condition.getRpingTaskIds(), localeMessage.getMessage("messageConfig.PECC"));
                    break;
                default:
                    throw new ServiceException(localeMessage.getMessage("messageConfig.PETCCT"));
            }

        }
    }

    private void positiveInteger(String data, String msg) throws Exception {
        String[] split = data.split(",");
        for (String str : split) {
            //判断是否为正整数
            Boolean strResult = str.matches(BaseConstant.POSITIVE);
            if (!strResult) {
                throw new ServiceException(msg);
            }
        }

    }

    private void validatedCompare(MessageConfigCondition condition) throws Exception {
        Boolean compare = isLegal(condition.getCompare().toString(), BaseConstant.ONE_TWO);
        if (!compare) {
            throw new ServiceException(localeMessage.getMessage("messageConfig.PETCC"));
        }
    }

    private void validatedAlarmType(String alarmType) throws Exception {

        String[] split = alarmType.split(",");
        for (String str : split) {
            Boolean legal = isLegal(str, BaseConstant.ONE_EIGHT);
            if (!legal) {
                throw new ServiceException(localeMessage.getMessage("messageConfig.PETCAT"));
            }
        }
    }

    private Boolean isLegal(String type, String regexp) {
        return type.matches(regexp);
    }

    @Override
    public void deleteMessageConfig(String ids) {
        messageConfigDao.deleteMessageConfig(ids);
        messageConfigDao.deleteMessageCondition(ids);
        if (StringUtils.isNotBlank(ids)) {
            List<Integer> idsInt = Arrays.asList(ids.split(",")).stream().map(id -> Integer.parseInt(id)).collect(Collectors.toList());
            messageConfigDao.batchDeleteMessageConfigPushTime(idsInt);
        }
    }

    @Override
    public void updateState(String ids, Integer status) {
        messageConfigDao.updateState(ids, status, new Date());
    }

    @Override
    public PageList<VMessageUser> getUserList(List<Integer> orgIds, Integer creatorId, Integer orgId, String keywords, Integer pageNo, Integer pageSize) {
        PageList<VMessageUser> users = userQueryService.findMessageUserPage(orgIds, creatorId, orgId, keywords, pageNo, pageSize);
        return users;
    }

    @Override
    public Map<String, Object> getMsgConfigById(Integer id, List<Integer> orgIds, Integer creatorId) {

        Map<String, Object> map = new HashMap<>(2);
        MessageConfig messageConfig = messageConfigDao.getMsgConfigById(id);
        if (Objects.isNull(messageConfig)) {
            return map;
        }
        DialTaskTimePo dateTime = messageConfigDao.getDateTimesById(id);
        if (null != dateTime) {
            messageConfig.setTimeListStr(dateTime.getTime());
        }
        Map<Integer, VConResult> userMap = new HashMap<>(16);
        List<VConResult> userNameList = messageConfigDao.getUserNameList();
        if (!CollectionUtils.isEmpty(userNameList)) {
            userNameList.forEach(vConResult -> userMap.put(vConResult.getId(), vConResult));
        }
        List<VConResult> userList = new LinkedList<>();
        if (StringUtils.isNotBlank(messageConfig.getPushToUser())) {
            String[] userIds = messageConfig.getPushToUser().split(",");
            for (String userId : userIds) {
                userList.add(userMap.get(Integer.parseInt(userId)));
            }
        }
        messageConfig.setUserList(userList);

        List<MessageConfigCondition> conditions = messageConfigDao.getConByConfigId(id);
        if (conditions != null && conditions.size() > 0) {
            Map<Integer, VConResult> groupMap = new HashMap<>(16);
            Map<Integer, VConResult> dialConMap = new HashMap<>(16);
            Map<Integer, VConResult> snmpDevMap = new HashMap<>(16);
            Map<Integer, VConResult> sysGetherMap = new HashMap<>(16);
            Map<Integer, VConResult> rpingTaskMap = new HashMap<>(16);
            List<VConResult> groupList = messageConfigDao.getGroupList();
            if (!CollectionUtils.isEmpty(groupList)) {
                groupList.forEach(vConResult -> groupMap.put(vConResult.getId(), vConResult));
            }
            List<VConResult> dialConList = messageConfigDao.getDialConList();
            if (!CollectionUtils.isEmpty(dialConList)) {
                dialConList.forEach(vConResult -> dialConMap.put(vConResult.getId(), vConResult));
            }
            List<VConResult> snmpDevList = messageConfigDao.getSnmpDevList();
            if (!CollectionUtils.isEmpty(snmpDevList)) {
                snmpDevList.forEach(vConResult -> snmpDevMap.put(vConResult.getId(), vConResult));
            }
            List<VConResult> sysGetherList = messageConfigDao.getSysGetherList();
            if (!CollectionUtils.isEmpty(sysGetherList)) {
                sysGetherList.forEach(vConResult -> sysGetherMap.put(vConResult.getId(), vConResult));
            }
            List<VRingVo> rpingTaskConList = messageConfigDao.getRpingTaskList();
            if (!CollectionUtils.isEmpty(rpingTaskConList)) {
                rpingTaskConList.forEach(vo -> {
                    // 处理设备名称
                    String sysname = vo.getSysName();
                    String deviceName = vo.getDeviceName();
                    String showLocalIp = vo.getShowLocalIp();
                    String showPeerIp = vo.getShowPeerIp();
                    String localIpAndPeerIp = "(" + showLocalIp + "-" + showPeerIp + ")";
                    if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(deviceName) && com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(sysname)) {
                        // 采集名称（设备名称）
                        vo.setDeviceName(deviceName + "(" + sysname + ")");
                    } else if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(deviceName)) {
                        // 只有采集名称
                        vo.setDeviceName(deviceName + "(--)");
                    } else if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(sysname)) {
                        // 只有设备名称
                        vo.setDeviceName("--(" + sysname + ")");
                    } else {
                        vo.setDeviceName("--");
                    }
                    vo.setDeviceName(vo.getDeviceName() + localIpAndPeerIp);
                    VConResult vConResult = new VConResult();
                    vConResult.setId(vo.getTaskId());
                    vConResult.setName(vo.getDeviceName());
                    rpingTaskMap.put(vo.getTaskId(), vConResult);
                });
            }

            Iterator<MessageConfigCondition> conditionIterator = conditions.iterator();
            while (conditionIterator.hasNext()) {
                MessageConfigCondition condition = conditionIterator.next();
                if (Objects.isNull(condition.getType())) {
                    continue;
                }
                if (condition.getType() == 1) {
                    if (StringUtils.isNotBlank(condition.getGroupIds())) {
                        String[] groupIds = condition.getGroupIds().split(",");
                        if (groupIds != null && groupIds.length > 0) {
                            List<String> list = new ArrayList<>(Arrays.asList(groupIds));
                            List<VConResult> conList = new LinkedList<>();
                            Iterator<String> iterator = list.iterator();
                            while (iterator.hasNext()) {
                                String groupId = iterator.next();
                                VConResult conResult = groupMap.get(Integer.parseInt(groupId));
                                if (Objects.isNull(conResult)) {
                                    iterator.remove();
                                } else {
                                    conList.add(conResult);
                                }
                            }
                            if (conList == null || conList.size() == 0) {
                                //表示该条件唯一的分组被删除，去掉整个条件
                                conditionIterator.remove();
                            } else {
                                condition.setGroupList(conList);
                                condition.setGroupIds(StringUtils.join(list, ","));
                            }
                        }
                    }


                } else if (condition.getType() == 3) {
                    if (StringUtils.isNotBlank(condition.getProbeTaskIds())) {
                        String[] dialIds = condition.getProbeTaskIds().split(",");
                        if (dialIds != null && dialIds.length > 0) {
                            List<String> list = new ArrayList<>(Arrays.asList(dialIds));
                            List<VConResult> conList = new LinkedList<>();
                            Iterator<String> iterator = list.iterator();
                            while (iterator.hasNext()) {
                                String dialId = iterator.next();
                                VConResult conResult = dialConMap.get(Integer.parseInt(dialId));
                                if (Objects.isNull(conResult)) {
                                    iterator.remove();
                                } else {
                                    conList.add(conResult);
                                }
                            }
                            if (conList == null || conList.size() == 0) {
                                //表示该条件唯一的分组被删除，去掉整个条件
                                conditionIterator.remove();
                            } else {
                                condition.setProbeTaskList(conList);
                                condition.setProbeTaskIds(StringUtils.join(list, ","));
                            }
                        }
                    }
                } else if (condition.getType() == 4) {
                    if (StringUtils.isNotBlank(condition.getSnmpTaskIds())) {
                        String[] snmpIds = condition.getSnmpTaskIds().split(",");
                        if (snmpIds != null && snmpIds.length > 0) {
                            List<String> list = new ArrayList<>(Arrays.asList(snmpIds));
                            List<VConResult> conList = new LinkedList<>();
                            Iterator<String> iterator = list.iterator();
                            while (iterator.hasNext()) {
                                String dialId = iterator.next();
                                VConResult conResult = snmpDevMap.get(Integer.parseInt(dialId));
                                if (Objects.isNull(conResult)) {
                                    iterator.remove();
                                } else {
                                    conList.add(conResult);
                                }
                            }
                            if (conList == null || conList.size() == 0) {
                                //表示该条件唯一的分组被删除，去掉整个条件
                                conditionIterator.remove();
                            } else {
                                condition.setSnmpTaskList(conList);
                                condition.setSnmpTaskIds(StringUtils.join(list, ","));
                            }
                        }
                    }

                } else if (condition.getType() == 11) {
                    if (StringUtils.isNotBlank(condition.getSnmpDevInfoIds())) {
                        String[] SnmpDevInfoIds = condition.getSnmpDevInfoIds().split(",");
                        if (SnmpDevInfoIds != null && SnmpDevInfoIds.length > 0) {
                            List<String> list = new ArrayList<>(Arrays.asList(SnmpDevInfoIds));
                            List<VConResult> conList = new LinkedList<>();
                            Iterator<String> iterator = list.iterator();
                            while (iterator.hasNext()) {
                                String dialId = iterator.next();
                                VConResult conResult = sysGetherMap.get(Integer.parseInt(dialId));
                                if (Objects.isNull(conResult)) {
                                    iterator.remove();
                                } else {
                                    conList.add(conResult);
                                }
                            }
                            if (conList == null || conList.size() == 0) {
                                //表示该条件唯一的分组被删除，去掉整个条件
                                conditionIterator.remove();
                            } else {
                                condition.setSnmpDevInfoList(conList);
                                condition.setSnmpDevInfoIds(StringUtils.join(list, ","));
                            }
                        }
                    }

                } else if (condition.getType() == 15) {
                    if (StringUtils.isNotBlank(condition.getRpingTaskIds())) {
                        String[] rpingTaskIds = condition.getRpingTaskIds().split(",");
                        if (rpingTaskIds != null && rpingTaskIds.length > 0) {
                            List<String> list = new ArrayList<>(Arrays.asList(rpingTaskIds));
                            List<VConResult> conList = new LinkedList<>();
                            Iterator<String> iterator = list.iterator();
                            while (iterator.hasNext()) {
                                String rpingTaskId = iterator.next();
                                VConResult conResult = rpingTaskMap.get(Integer.parseInt(rpingTaskId));
                                if (Objects.isNull(conResult)) {
                                    iterator.remove();
                                } else {
                                    conList.add(conResult);
                                }
                            }
                            if (conList == null || conList.size() == 0) {
                                //表示该条件唯一的分组被删除，去掉整个条件
                                conditionIterator.remove();
                            } else {
                                condition.setRpingTaskList(conList);
                                condition.setRpingTaskIds(StringUtils.join(list, ","));
                            }
                        }
                    }
                }

            }
        }

        // 去重逻辑
        conditions = duplicateVerification(conditions);
        map.put("msgConfig", messageConfig);
        map.put("msgConfigCon", conditions);

        return map;
    }

    private List<MessageConfigCondition> duplicateVerification(List<MessageConfigCondition> configConditions) {
        if (CollectionUtils.isEmpty(configConditions)) {
            return configConditions;
        }
        Map<String, MessageConfigCondition> lists = new LinkedHashMap<>();
        for (MessageConfigCondition configCondition : configConditions) {
            configCondition.setGroupIds(conditionSort(configCondition.getGroupIds()));
            configCondition.setProbeTaskIds(conditionSort(configCondition.getProbeTaskIds()));
            configCondition.setRpingTaskIds(conditionSort(configCondition.getRpingTaskIds()));
            configCondition.setSnmpDevInfoIds(conditionSort(configCondition.getSnmpDevInfoIds()));
            configCondition.setSnmpTaskIds(conditionSort(configCondition.getSnmpTaskIds()));
            configCondition.setAlarmType(conditionSort(configCondition.getAlarmType()));

            String uniquenessKey = configCondition.getUniquenessKey();
            lists.putIfAbsent(uniquenessKey, configCondition);
        }
        return Lists.newArrayList(lists.values());
    }

    private String conditionSort(String text) {
        if (StringUtils.isBlank(text)) {
            return text;
        }
        List<Integer> ids = ListUtils.StringToList(text);
        Collections.sort(ids);
        return StringUtils.join(ids, ",");

    }

    @Override
    public PageList<MessageConfig> getMsgConfigList(String keywords, Integer pageNo, Integer pageSize, List<Integer> orgIds, Integer creatorId) {

        List<Integer> userIdList = new ArrayList<Integer>();
        /*Map<Integer, String> messageConfigPushTimeMap = new LinkedHashMap<>();*/
        if (StringUtils.isNotEmpty(keywords)) {
            PageList<VMessageUser> userList = userQueryService.findMessageUserPage(orgIds, creatorId, null, keywords, 1, 10000);
            for (VMessageUser user : userList) {
                userIdList.add(user.getId());
            }
            if (userIdList.size() == 0) {
                userIdList.add(-1);
            }
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<MessageConfig> messageConfigPageList = messageConfigDao.getMsgConfigList(userIdList, keywords, orgIds, creatorId, pageBounds);
        /*if(!CollectionUtils.isEmpty(messageConfigPageList)){
            List<Integer> ids = messageConfigPageList.stream().map(MessageConfig::getId).collect(Collectors.toList());
            if (CollectionUtils.isEmpty(messageConfigPushTimeMap)) {
                List<DialTaskTimePo> dateTimes = messageConfigDao.getDateTimes(ids);
                if (!CollectionUtils.isEmpty(dateTimes)) {
                    messageConfigPushTimeMap = dateTimes.stream().collect(Collectors.toMap(DialTaskTimePo::getTaskId, DialTaskTimePo::getTime));
                }
            }
            Map<Integer, String> finalMessageConfigPushTimeMap = messageConfigPushTimeMap;
            messageConfigPageList.forEach(item->{
                item.setTimeListStr(finalMessageConfigPushTimeMap.getOrDefault(item.getId(), null));
            });
        }*/
        return messageConfigPageList;
    }

    @Override
    public List<MessageConfig> getByIds(String ids) {
        return messageConfigDao.getByIds(ids);
    }

    @Override
    public void update(MessageConfig messageConfig, String condition) throws Exception {
        //校验MessageConfig
        validatedMessageConfig(messageConfig);

        messageConfigDao.deleteCon(messageConfig.getId());
        messageConfig.setCreateTime(new Date());
        messageConfigDao.update(messageConfig);

        //保存执行时间段
        messageConfigDao.deleteMessageConfigPushTime(messageConfig.getId());
        this.saveMessageConfigPushTime(messageConfig);

        if (StringUtils.isNotEmpty(condition)) {

            if (JsonUtils.isJSON2(condition)) {

                List<MessageConfigCondition> conditionList = JsonUtils.jsonToList(condition, MessageConfigCondition.class);

                //数据校验
                messageConfigService.validatedCondition(conditionList);

                for (MessageConfigCondition configCondition : conditionList) {
                    configCondition.setConfigId(messageConfig.getId());
                }
                messageConfigDao.addMessageCondition(conditionList);
            } else {
                //错误格式
                throw new ServiceException(localeMessage.getMessage("messageConfig.PECC"));
            }
        }
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP_QUERY_MANAGE)
    public PageList<VMessageGroup> getGroupPulldown(String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return messageConfigDao.getGroupPulldown(keywords, orgIds, creatorId, pageBounds);
    }

    @Override
    public PageList<VMessageDialConfig> getDialPulldown(Integer taskType, Integer configType, String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return messageConfigDao.getDialPulldown(taskType, configType, keywords, orgIds, creatorId, pageBounds);
    }

    @Override
    public PageList<VMessageSnmpDev> getSnmpPulldown(String keywords, List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize, Integer orgId) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        return messageConfigDao.getSnmpPulldown(keywords, orgIds, creatorId, orgId, pageBounds);
    }

    @Override
    public MessageConfig getMsgById(Integer id) {
        /*MessageConfig dbMessageConfig = messageConfigDao.getMsgConfigById(id);
        if(null != dbMessageConfig){
            DialTaskTimePo dateTime = messageConfigDao.getDateTimesById(id);
            if(null != dateTime){
                dbMessageConfig.setTimeListStr(dateTime.getTime());
            }
        }*/
        return messageConfigDao.getMsgConfigById(id);
    }

    @Override
    public List<MessageConfig> checkPushUser(String pushToUser, Integer id) throws ServiceException {
        String[] users = pushToUser.split(",");
        for (int i = 0; i < users.length; i++) {
            String userId = users[i];
//            校验传入的userId是否是int  不是则传参错误
            try {
                Integer userIdInt = Integer.valueOf(userId);
                if (userIdInt < 1) {
                    throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPU"));
                }
                //            查询用户是否存在
                User byUserId = userQueryService.findByUserId(userIdInt);
                if (byUserId == null) {
                    throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPU"));
                }
            } catch (Exception e) {
                throw new ServiceException(localeMessage.getMessage("messageConfig.PETCPU"));
            }
        }
        List<MessageConfig> configs = messageConfigDao.findByPushUser(pushToUser, id);
        if (CollectionUtils.isEmpty(configs)) {
            return new ArrayList<MessageConfig>();
        }
        if (configs.size() != 0) {
            return configs;
        }
        return new ArrayList<MessageConfig>();
    }
}
