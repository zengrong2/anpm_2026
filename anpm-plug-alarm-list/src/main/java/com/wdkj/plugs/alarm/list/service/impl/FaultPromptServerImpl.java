package com.wdkj.plugs.alarm.list.service.impl;

import cn.hutool.core.map.MapUtil;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.alarm.list.dao.mysql.IFaultDao;
import com.wdkj.plugs.alarm.list.service.FaultPromptServer;
import com.wdkj.plugs.core.event.UserLogoutParam;
import com.wdkj.plugs.core.event.UserLogoutSuccessEvent;
import com.wdkj.plugs.model.bo.MessagePromptQuery;
import com.wdkj.plugs.model.vo.alarm.FaultPromptParam;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.thread.TreadPoolUtil;
import jakarta.annotation.Resource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationListener;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/7/18
 * 描述：
 */
@Service
public class FaultPromptServerImpl implements FaultPromptServer, InitializingBean, DisposableBean, ApplicationListener<UserLogoutSuccessEvent> {

    protected static final Logger logger = LoggerFactory.getLogger(FaultPromptServerImpl.class);

    private final Map<String, FaultPromptParam> dataMap = new ConcurrentHashMap<>(255);

    @Resource
    private IFaultDao faultMapper;

    /**
     * 是否终止线程
     */
    private final AtomicBoolean running = new AtomicBoolean(true);


    private FaultPromptParam getParam(String currentTokenId) {
        FaultPromptParam faultPromptParam = dataMap.get(currentTokenId);
        if (faultPromptParam == null) {
            addDataMap(currentTokenId);
            faultPromptParam = dataMap.get(currentTokenId);
        } else {
            // 设置最后的请求时间
            faultPromptParam.setLastHandleTime(System.currentTimeMillis());
        }
        return faultPromptParam;
    }

    /***
     *   其他告警的最小ID
     */
    @Override
    public Integer getParamById(String currentTokenId) {
        Integer otherAlarmIdMin = getParam(currentTokenId).getOtherAlarmIdMin();
        return otherAlarmIdMin <= 0 ? null : otherAlarmIdMin;
    }

    /***
     *   中断告警的最小ID
     */
    @Override
    public Integer getParamByBrominId(String currentTokenId) {
        Integer idMin = getParam(currentTokenId).getInterruptAlarmIdMin();
        return idMin <= 0 ? null : idMin;
    }

    /***
     *   劣化告警的最小ID
     */
    @Override
    public Integer getParamByDegminId(String currentTokenId) {
        Integer idMin = getParam(currentTokenId).getDeteriorationAlarmIdMin();
        return idMin <= 0 ? null : idMin;
    }

    @Override
    public void clearAll() {
        dataMap.values().forEach(faultPromptParam -> {
            faultPromptParam.clearAll();
        });
        dataMap.clear();

    }

    @Override
    public void clear(String currentTokenId) {
        if (StringUtils.isBlank(currentTokenId)) {
            return;
        }
        FaultPromptParam faultPromptParam = dataMap.remove(currentTokenId);
        if (faultPromptParam != null) {
            faultPromptParam.clearAll();
        }
    }

    @Override
    public MessagePromptQuery getPrompt(Integer userId) {
        Map<String, Object> prompt = faultMapper.getPrompt(userId);
        MessagePromptQuery query = new MessagePromptQuery();
        if (Objects.nonNull(prompt)) {
            query.setPopFlagBreak(MapUtil.getInt(prompt, "pop_flag_break", 0));
            query.setPopFlagDegradation(MapUtil.getInt(prompt, "pop_flag_degradation", 0));
            query.setPopFlagElse(MapUtil.getInt(prompt, "pop_flag_else", 0));
        }
        return query;
    }

    @Override
    public void clearOther(String currentTokenId) {
        FaultPromptParam faultPromptParam = dataMap.get(currentTokenId);
        if (faultPromptParam != null) {
            faultPromptParam.getOtherAlarmIds().clear();
            faultPromptParam.setOtherAlarmIdMin(0);
        }
    }

    @Override
    public void clearDeterioration(String currentTokenId) {
        FaultPromptParam faultPromptParam = dataMap.get(currentTokenId);
        if (faultPromptParam != null) {
            faultPromptParam.getDeteriorationAlarmIds().clear();
            faultPromptParam.setDeteriorationAlarmIdMin(0);
        }
    }

    @Override
    public void clearInterrupt(String currentTokenId) {
        FaultPromptParam faultPromptParam = dataMap.get(currentTokenId);
        if (faultPromptParam != null) {
            faultPromptParam.getInterruptAlarmIds().clear();
            faultPromptParam.setInterruptAlarmIdMin(0);
        }
    }

    @Override
    public void cancelPrompt(MessagePromptQuery prompt, String currentToken) {
        // 中断弹窗提示 1 显示 0 不显示
        int popFlagBreak = prompt.getPopFlagBreak();
        // 劣化弹窗提示 1 显示 0 不显示
        int popFlagDegradation = prompt.getPopFlagDegradation();
        // 其他弹窗提示 1 显示 0 不显示
        int popFlagOther = prompt.getPopFlagElse();

        FaultPromptParam faultPromptParam = dataMap.get(currentToken);
        if (popFlagBreak == 0 && faultPromptParam != null) {
            faultPromptParam.getInterruptAlarmIds().clear();
            faultPromptParam.setInterruptAlarmIdMin(0);
        }

        if (popFlagDegradation == 0 && faultPromptParam != null) {
            faultPromptParam.getDeteriorationAlarmIds().clear();
            faultPromptParam.setDeteriorationAlarmIdMin(0);
        }

        if (popFlagOther == 0 && faultPromptParam != null) {
            faultPromptParam.getOtherAlarmIds().clear();
            faultPromptParam.setOtherAlarmIdMin(0);
        }


    }

    /***
     *   添加初始化数据
     */
    private void addDataMap(String currentTokenId) {
        dataMap.putIfAbsent(currentTokenId, new FaultPromptParam());
        // 设置最后的请求时间
        dataMap.get(currentTokenId).setLastHandleTime(System.currentTimeMillis());
    }

    @Override
    public List<Map<String, Object>> transformInterrupt(List<Map<String, Object>> bro, String currentTokenId) {
        if (StringUtils.isBlank(currentTokenId)) {
            return bro;
        }
        addDataMap(currentTokenId);
        if (CollectionUtils.isEmpty(bro)) {
            return bro;
        }
        return processing(bro, currentTokenId, TypeEnum.TYPE1);
    }

    @Override
    public List<Map<String, Object>> transformDeterioration(List<Map<String, Object>> deg, String currentTokenId) {
        if (StringUtils.isBlank(currentTokenId)) {
            return deg;
        }
        addDataMap(currentTokenId);
        if (CollectionUtils.isEmpty(deg)) {
            return deg;
        }
        return processing(deg, currentTokenId, TypeEnum.TYPE2);
    }

    @Override
    public List<Map<String, Object>> transformOther(List<Map<String, Object>> hint, String currentTokenId) {
        if (StringUtils.isBlank(currentTokenId)) {
            return hint;
        }
        addDataMap(currentTokenId);
        if (CollectionUtils.isEmpty(hint)) {
            return hint;
        }
        return processing(hint, currentTokenId, TypeEnum.TYPE3);
    }

    private List<Map<String, Object>> processing(List<Map<String, Object>> newData, String currentTokenId, TypeEnum typeEnum) {
        if (CollectionUtils.isEmpty(newData)) {
            return newData;
        }

        List<String> existsAlarmIds = getExistsAlarmIds(currentTokenId, typeEnum);
        List<String> newAlarmIds = new ArrayList<>(50);
        Integer[] mins = new Integer[]{Integer.MAX_VALUE};
        newData = newData.stream().filter(data -> {
            String key = getKey(data);
            mins[0] = Math.min(mins[0], MapUtil.getInt(data, "id", 0));
            if (!existsAlarmIds.contains(key)) {
                newAlarmIds.add(key);
                return true;
            }
            return false;
        }).collect(Collectors.toList());

        // 重新赋值数据
        if (!CollectionUtils.isEmpty(newAlarmIds)) {
            existsAlarmIds.addAll(newAlarmIds);
        }
        // 设置最小值
        setMinValue(currentTokenId, typeEnum, mins[0]);
        return newData;
    }

    private void setMinValue(String currentTokenId, TypeEnum typeEnum, Integer min) {
        if (TypeEnum.TYPE3.equals(typeEnum)) {
            dataMap.get(currentTokenId).setOtherAlarmIdMin(min);
        } else if (TypeEnum.TYPE2.equals(typeEnum)) {
            dataMap.get(currentTokenId).setDeteriorationAlarmIdMin(min);
        } else if (TypeEnum.TYPE1.equals(typeEnum)) {
            dataMap.get(currentTokenId).setInterruptAlarmIdMin(min);
        }
    }

    private List<String> getExistsAlarmIds(String currentTokenId, TypeEnum typeEnum) {
        List<String> existsAlarmIds = Lists.newArrayList();
        if (TypeEnum.TYPE3.equals(typeEnum)) {
            existsAlarmIds = dataMap.get(currentTokenId).getOtherAlarmIds();
        } else if (TypeEnum.TYPE2.equals(typeEnum)) {
            existsAlarmIds = dataMap.get(currentTokenId).getDeteriorationAlarmIds();
        } else if (TypeEnum.TYPE1.equals(typeEnum)) {
            existsAlarmIds = dataMap.get(currentTokenId).getInterruptAlarmIds();
        }
        return existsAlarmIds;
    }

    private String getKey(Map<String, Object> data) {
        String id = MapUtil.getStr(data, "id", "0");
        String recoveryed = MapUtil.getStr(data, "recoveryed", "-1");
        return id + "_" + recoveryed;
    }


    @Override
    public void destroy() throws Exception {
        this.clearAll();
        running.set(false);
        TreadPoolUtil.getInstance().shutdown();
    }

    @Override
    public void onApplicationEvent(UserLogoutSuccessEvent event) {
        UserLogoutParam userLoginOutParam = event.getUserLogoutParam();
        if (userLoginOutParam != null) {
            logger.info("退出成功，清空消息推送记录：{}", userLoginOutParam.getTokenId());
            this.clear(userLoginOutParam.getTokenId());
        }

    }

    @Override
    public void afterPropertiesSet() throws Exception {
        ExecutorService executorService = PendingSingleThreadPoolUtils.getPendingSingleThreadPool();
        executorService.execute(() -> {
            while (running.get()) {
                try {
                    for (Map.Entry<String, FaultPromptParam> entry : dataMap.entrySet()) {
                        FaultPromptParam value = entry.getValue();
                        // 处理条件：删除过期的数据，从新设置最小值的数据
                        if (dataReady(value.getLastHandleTime())) {
                            logger.info("超时了没有获取数据，应该删除掉：{}", entry.getKey());
                            this.clear(entry.getKey());
                            continue;
                        }
                        // 重新设置最小值
//                        resetMinimumValue(value);
                    }
                    TimeUnit.SECONDS.sleep(40);
                } catch (Exception e) {
                    logger.warn("error", e);
                }
            }
        });
    }

    private void resetMinimumValue(FaultPromptParam value) {
        resetMinimumValue(value, TypeEnum.TYPE3);
        resetMinimumValue(value, TypeEnum.TYPE2);
        resetMinimumValue(value, TypeEnum.TYPE1);
    }

    private boolean isNotEmpty(List<String> existsAlarmIds) {
        return !CollectionUtils.isEmpty(existsAlarmIds) && existsAlarmIds.size() > 1;
    }

    private void resetMinimumValue(FaultPromptParam value, TypeEnum typeEnum) {
        List<String> existsAlarmIds = Lists.newArrayList();
        Integer existsMin = 0;
        if (TypeEnum.TYPE3.equals(typeEnum)) {
            existsAlarmIds = value.getOtherAlarmIds();
            existsMin = value.getOtherAlarmIdMin();
        } else if (TypeEnum.TYPE2.equals(typeEnum)) {
            existsAlarmIds = value.getDeteriorationAlarmIds();
            existsMin = value.getDeteriorationAlarmIdMin();
        } else if (TypeEnum.TYPE1.equals(typeEnum)) {
            existsAlarmIds = value.getInterruptAlarmIds();
            existsMin = value.getInterruptAlarmIdMin();
        }

        // 2、重新设置最小值
        if (isNotEmpty(existsAlarmIds) && existsMin > 0) {

            synchronized (value) {
                // 统计次数，是不是 恢复和触发都推送了
                List<String> ids = Lists.newArrayList(existsAlarmIds);
                Map<Integer, Integer> dataCountMap = Maps.newHashMap();
                for (String id : ids) {
                    String[] strs = StringUtils.split(id, "_");
                    Integer alarmId = Integer.valueOf(strs[0]);
                    Integer count = dataCountMap.getOrDefault(alarmId, 0);
                    count = count + 1;
                    dataCountMap.put(alarmId, count);
                }
                Iterator<String> iterator = ids.iterator();
                Integer min = Integer.MAX_VALUE;
                while (iterator.hasNext()) {
                    String[] strs = StringUtils.split(iterator.next(), "_");
                    Integer alarmId = Integer.valueOf(strs[0]);
                    min = Math.min(min, alarmId);
                    if (alarmId < existsMin && dataCountMap.get(alarmId) >= 2) {
                        iterator.remove();
                        continue;
                    }
                }


                if (TypeEnum.TYPE3.equals(typeEnum)) {
                    value.getOtherAlarmIds().clear();
                    value.getOtherAlarmIds().addAll(ids);
                    value.setOtherAlarmIdMin(min);
                } else if (TypeEnum.TYPE2.equals(typeEnum)) {
                    value.getDeteriorationAlarmIds().clear();
                    value.getDeteriorationAlarmIds().addAll(ids);
                    value.setDeteriorationAlarmIdMin(min);
                } else if (TypeEnum.TYPE1.equals(typeEnum)) {
                    value.getInterruptAlarmIds().clear();
                    value.getInterruptAlarmIds().addAll(ids);
                    value.setInterruptAlarmIdMin(min);
                }
            }
        }
    }

    /**
     * 1. 时间超限 ， 5分钟就失效了
     *
     * @return
     */
    private boolean dataReady(long lastHandleTime) {
        return (System.currentTimeMillis() - lastHandleTime >= 5 * 60 * 1000L);
    }


    private static class PendingSingleThreadPoolUtils {
        /**
         * 业务：实现pending队列的单线程池
         * 配置：核心线程可以被回收，当线程池无被引用且无核心线程数，应当被回收
         * 动态线程池且被Spring管理：false
         */
        public static ExecutorService getPendingSingleThreadPool() {
            return TreadPoolUtil.getInstance().getExecutor();

        }

    }
}
