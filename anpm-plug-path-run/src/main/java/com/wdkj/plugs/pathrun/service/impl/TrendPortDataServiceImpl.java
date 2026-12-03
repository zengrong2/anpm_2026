package com.wdkj.plugs.pathrun.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.service.ICodeTableQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.vo.RateVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import com.wdkj.plugs.model.vo.VSpecialFlowVo;
import com.wdkj.plugs.model.vo.VTrendEntity;
import com.wdkj.plugs.pathrun.dao.click.IClickTrendPortMapper;
import com.wdkj.plugs.pathrun.dao.mysql.ITrendPortDataDao;
import com.wdkj.plugs.pathrun.dao.mysql.SpecialMatchFlowMapper;
import com.wdkj.plugs.pathrun.service.ITrendPortDataService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/7
 * 描述：
 */
@Service
public class TrendPortDataServiceImpl implements ITrendPortDataService {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(TrendPortDataServiceImpl.class);

    @Autowired
    private SpecialMatchFlowMapper specialMatchFlowMapper;

    @Autowired
    private ITrendPortDataDao trendPortDataDao;
    @Autowired
    private IClickTrendPortMapper clickTrendPortMapper;
    @Resource
    private ICodeTableQueryService codeTableQueryService;


    @Override
    public VTrendEntity<?> getFlowTrend(TrendRequestQuery trendRequestQuery) {
        log.info(localeMessage.getMessage("pathRun.TPTDRP"), JsonUtils.obj2json(trendRequestQuery));
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<>();

        trendEntity.setLineOne(Lists.newLinkedList());
        trendEntity.setLineTwo(Lists.newLinkedList());
        trendEntity.setOutUseRateList(Lists.newLinkedList());
        trendEntity.setInUseRateList(Lists.newLinkedList());
        trendEntity.setBandwidthWarningList(Lists.newLinkedList());

        trendEntity.setLineOnetotal(0);
        trendEntity.setLineTwototal(0);

        if (Objects.isNull(trendRequestQuery.getDeviceId())) {
            log.info(localeMessage.getMessage("pathRun.TPTDRPTDIIE"));
            return trendEntity;
        }
        if(trendRequestQuery.getDeviceId() == BaseConstant.FIGURE_INVALID){
            return trendEntity;
        }
        SnmpDevPortVo snmpDevPortVos = trendPortDataDao.queryPortById(trendRequestQuery.getInterfaceId());
        if (Objects.isNull(snmpDevPortVos)) {
            log.info(localeMessage.getMessage("pathRun.TPTDPIHBD"));
            trendEntity.setErrorMsg("端口信息数据不存在");
            return trendEntity;
        }

        String startTime = trendRequestQuery.getStartTime();
        String endTime = trendRequestQuery.getEndTime();

        trendRequestQuery.setInterfaceIds(Lists.newArrayList(trendRequestQuery.getInterfaceId()));

        List<String> dateList = new LinkedList<>();
        //  0 天,1 小时，2 分钟，3 秒 ，4 秒
        Integer level = trendRequestQuery.getLevel();
        if (Objects.isNull(level)) {
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DATA_TREND_TYPE, false).ordinal();
        }
        // 0 天,1 小时，2 分钟，3 秒 ，4 秒
        // 周期粒度
        Integer levelDuration = 1;
        // 原始粒度 1 秒，2 分钟，3 小时
        if (level == FIGURE_2 || level == FIGURE_3 || level == FIGURE_4) {
            // 获取粒度
            levelDuration = handleLevelTypeAndDuration(trendRequestQuery);
            level = trendRequestQuery.getLevel();
        }
        // 设置频率
        trendRequestQuery.setLevelDuration(levelDuration);

        // 0 天,1 小时，2 分钟，3 秒(仅高频ping适用)，4 秒
        if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_DAY) {
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_DAY, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_HOUR) {
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_HOUR, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_MINUTE) {
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_MINUTE, levelDuration);
        } else {
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_SECOND, levelDuration);
        }
        String tableName = DynamicTableContext.genSnmpFlowTableName(trendRequestQuery.getDeviceId());
        trendRequestQuery.setSnmpFlowTableName(tableName);
        List<VSpecialFlowVo> flowTrend = clickTrendPortMapper.getPortFlowTrend(trendRequestQuery);
        if (CollectionUtils.isEmpty(flowTrend)) {
            trendEntity.setLineTwo(Collections.EMPTY_LIST);
            trendEntity.setLineOne(Collections.EMPTY_LIST);
            return trendEntity;
        }

        // 带宽警戒线
        BigDecimal upstreamWarningBandwidth = null;
        // 接口带宽
        BigDecimal bandwidth = null;
        if (Objects.nonNull(snmpDevPortVos.getBandwidth())) {
            bandwidth = new BigDecimal(snmpDevPortVos.getBandwidth());
            Integer monitorRate = queryDeviceMonitorRate();
            if (Objects.nonNull(monitorRate)) {
                upstreamWarningBandwidth =
                        new BigDecimal(bandwidth.toPlainString())
                                .multiply(
                                        new BigDecimal(monitorRate)
                                                .divide(new BigDecimal(100),2,RoundingMode.HALF_UP)
                                ).setScale(2, RoundingMode.HALF_UP);
            }
        }


        Map<String, VSpecialFlowVo> flowDataCacheMap = flowTrend.stream().collect(Collectors.toMap(VSpecialFlowVo::getKey, t -> t));
        //入流速
        List<List<String>> inDataList = new LinkedList<>();
        //出流速
        List<List<String>> outDataList = new LinkedList<>();
        //入带宽利用率
        List<List<String>> inUseRateList = new LinkedList<>();
        //出带宽利用率
        List<List<String>> outUseRateList = new LinkedList<>();
        // 警戒线
        List<List<String>> bandwidthWarningList = new LinkedList<>();

        RateVo rateVo = specialMatchFlowMapper.queryRate(trendRequestQuery.getDeviceId(), 2);
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        long valTime = DateUtil.getInterValTime(rateVo.getRate(), rateVo.getRateUnit()) * 1000;
        Long beforeTime = null;
        Long currentTime = null;
        VSpecialFlowVo dataPointInfo = null;
        // 最大带宽
        BigDecimal maxBandwidth = new BigDecimal("-1");
        for (String dataTime : dateList) {
            try {
                currentTime = sdf.parse(dataTime).getTime();
            } catch (ParseException e) {
            }
            List<String> inData = Lists.newArrayList(dataTime, "");
            List<String> outData = Lists.newArrayList(dataTime, "");
            List<String> inUseRate = Lists.newArrayList(dataTime, "");
            List<String> outUseRate = Lists.newArrayList(dataTime, "");


            dataPointInfo = flowDataCacheMap.get(dataTime);
            if (dataPointInfo != null) {
                BigDecimal speed = dataPointInfo.getIntoSpeed();
                if (Objects.nonNull(speed)) {
                    maxBandwidth = maxBandwidth.max(speed);
                    inData.set(1, speed.setScale(2, RoundingMode.HALF_UP).toPlainString());
                }
                speed = dataPointInfo.getOutSpeed();
                if (Objects.nonNull(speed)) {
                    maxBandwidth = maxBandwidth.max(speed);
                    outData.set(1, speed.setScale(2, RoundingMode.HALF_UP).toPlainString());
                }
                BigDecimal rate = dataPointInfo.getIntoRate();
                if (Objects.nonNull(rate)) {
                    inUseRate.set(1, rate.setScale(2, RoundingMode.HALF_UP).toPlainString());
                }

                rate = dataPointInfo.getOutRate();
                if (Objects.nonNull(rate)) {
                    outUseRate.set(1, rate.setScale(2, RoundingMode.HALF_UP).toPlainString());
                }
            }
            inDataList.add(inData);
            outDataList.add(outData);
            if (Objects.nonNull(upstreamWarningBandwidth)) {
                bandwidthWarningList.add(Lists.newArrayList(dataTime, upstreamWarningBandwidth.toPlainString()));
            }
            if (dataPointInfo != null || (beforeTime != null && ((beforeTime + valTime) <= currentTime))) {
                beforeTime = currentTime;
                inDataList.add(inData);
                outDataList.add(outData);
                //计算入利用率
                inUseRateList.add(inUseRate);
                //计算出利用率
                outUseRateList.add(outUseRate);
                if (Objects.nonNull(upstreamWarningBandwidth)) {
                    bandwidthWarningList.add(Lists.newArrayList(dataTime, upstreamWarningBandwidth.toPlainString()));
                }
            }
        }

        // 获取流量纵坐标的最大值
        if (Objects.nonNull(upstreamWarningBandwidth)) {
            maxBandwidth = maxBandwidth.max(upstreamWarningBandwidth);
        }

        // 流量数据小于等于带宽时，纵坐标最大值为带宽
        if (Objects.nonNull(bandwidth) && maxBandwidth.compareTo(bandwidth) <= 0) {
            maxBandwidth = bandwidth;
        }

        trendEntity.setMaxBandwidth(PercentUtils.getPercentCeiling(maxBandwidth));


        trendEntity.setLineOnetotal(flowDataCacheMap.size());
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(flowDataCacheMap.size());
        trendEntity.setLineTwo(inDataList);
        trendEntity.setInUseRateList(inUseRateList);
        trendEntity.setOutUseRateList(outUseRateList);
        trendEntity.setBandwidthWarningList(bandwidthWarningList);

        return trendEntity;
    }

    private Integer queryDeviceMonitorRate() {
        CodeTable codeTable = codeTableQueryService.findByKey("PORT_MONITOR_RATE");
        if (Objects.nonNull(codeTable)) {
            String value = codeTable.getValue();
            if (StringUtils.isNotBlank(value)) {
                try {
                    return Integer.valueOf(value);
                } catch (Exception e) {
                    return null;
                }
            }
        }

        return null;
    }

    /**
     * 处理分析对象颗粒度类型和时长
     *
     * @param trendQuery
     */
    private Integer handleLevelTypeAndDuration(TrendRequestQuery trendQuery) {

        // 0 天,1 小时，2 分钟，3 秒
        Integer taskDialInterval = null;
        // 流速信息时间间隔
        // rateUnit : 2 分钟 ，3 小时 4 天 ， rate 具体的频率数据
        RateVo rate = specialMatchFlowMapper.queryRate(trendQuery.getDeviceId(), 2);
        if (rate != null) {
            Integer rateUnit = rate.getRateUnit();
            Integer rateRate = rate.getRate();
            if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                // 分钟
                taskDialInterval = rateRate * TASK_INTERVAL;
                trendQuery.setLevel(TrendUtils.QUERY_LEVEL.MINUTE.ordinal());
            } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                // 小时
                taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
                trendQuery.setLevel(TrendUtils.QUERY_LEVEL.HOUR.ordinal());
            }
        }

        int dialInterval = 0;
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / 60;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= FIGURE_0) {
                // 原始粒度
                dialInterval = taskDialInterval;
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    dialInterval = dialInterval;
                } else {
                    //其他颗粒度一个小时
                    dialInterval = 1;
                }
            }
        } else {
            dialInterval = 1;
        }
        return dialInterval;
    }
}
