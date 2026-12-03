package com.wdkj.plugs.pathrun.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.bo.RunReportQuery;
import com.wdkj.plugs.model.vo.VOrgTarget;
import com.wdkj.plugs.model.vo.VOverviewResult;
import com.wdkj.plugs.model.vo.VReportBrokenResult;
import com.wdkj.plugs.pathrun.dao.click.IClickRunReportDao;
import com.wdkj.plugs.pathrun.dao.mysql.IRunReportDao;
import com.wdkj.plugs.pathrun.service.IRunReportService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DevStatusTypeEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.num.RateUtils;
import com.wdkj.plugs.utils.percent.GoodRateUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.DecimalFormat;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.TemporalAdjusters;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @ClassName RunReportServiceImpl
 * @Description TODO
 * @Author liupan
 * @Date 2021/3/30 14:58
 */
@Service
public class RunReportServiceImpl implements IRunReportService {
	@Autowired
	private LocaleMessage localeMessage;
    private static Logger log = LoggerFactory.getLogger(RunReportServiceImpl.class);

    @Autowired
    private IRunReportDao runReportMapper;
    @Autowired
    private IClickRunReportDao clickRunReportDao;
    @Autowired
    public IOrgQueryService orgQueryService;

    private DateTimeFormatter pattern = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private DateTimeFormatter dfHour = DateTimeFormatter.ofPattern("yyyy-MM-dd 00:00:00");

    public static Double RUN_REPORT_BROKEN_USERATE = 99.0;
    public static Double RUN_REPORT_DEGR_GOODRATE = 95.0;
    public static Integer BROKEN_DATA_TOP = 5;
    public static Integer DEGR_DATA_TOP = 5;

    public RunReportQuery setTime(RunReportQuery param) throws Exception {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        LocalDateTime startTime = LocalDateTime.parse(param.getStartTime() + " 00:00:00", f);
        LocalDateTime endTime = LocalDateTime.parse(param.getEndTime() + " 00:00:00", f);
        Long days = Duration.between(startTime, endTime).toDays();

        String upStartTime = DateUtil.getAddOfSubDate(param.getStartTime(), 3, -days.intValue() - 1);
        param.setUpStartTime(upStartTime);

        String upEndTime = DateUtil.getAddOfSubDate(param.getStartTime(), 3, -1);
        param.setUpEndTime(upEndTime);
        //查询类型为当前月时调整逻辑，改为查询抽取天表数据，目的是在于和保持查询结果一致
        param.setDateType(3);
        return param;
    }

    @Override
    public VOverviewResult getLinkOverview(RunReportQuery param) throws Exception {
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        DateTimeFormatter f = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        if (param.getDateType() == 1) {
//            LocalDate date = LocalDate.parse(param.getStartTime(), fmt);
//            LocalDate endTime = date.with(TemporalAdjusters.lastDayOfMonth());
//            if (date.isEqual(LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()))) {
//                endTime = LocalDate.now().minusDays(1);
//            } else {
//                endTime = date.with(TemporalAdjusters.lastDayOfMonth());
//            }
//            param.setEndTime(endTime.toString());
            //计算上月时间
            String start = param.getStartTime().substring(0, 10);
            String upStartTime = DateUtil.getAddOfSubDate(start, 2, -1);
            String upEndTime = DateUtil.getAddOfSubDate(start, 2, -1);
            //进行转换
            LocalDate upDate = LocalDate.parse(upEndTime, fmt);
            LocalDate localDate = upDate.with(TemporalAdjusters.lastDayOfMonth()).plusDays(1);
            param.setUpStartTime(upStartTime + " 00:00:00");
            param.setUpEndTime(localDate.toString() + " 00:00:00");
            //查询类型为当前月时调整逻辑，改为查询抽取天表数据，目的是在于和保持查询结果一致
//            setTime(param);
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(param.getEndTime() + " 23:59:59");
        } else if (param.getDateType() == FIGURE_2) {
            //计算上周开始结束时间
            String start = param.getStartTime().substring(0, 10);
            String upStartTime = DateUtil.getAddOfSubDate(start, 3, -7);
            String upEndTime = DateUtil.getAddOfSubDate(upStartTime, 3, 7);
            param.setUpStartTime(upStartTime + " 00:00:00");
            param.setUpEndTime(upEndTime + " 00:00:00");
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(param.getEndTime() + " 23:59:59");
        } else {
//            String start = param.getStartTime() + " 00:00:00";
//            String endt = param.getEndTime() + " 23:59:59";
            LocalDateTime startTime = LocalDateTime.parse(param.getStartTime(), f);
            LocalDateTime endTime = LocalDateTime.parse(param.getEndTime(), f);
            Long days = Duration.between(startTime, endTime).toDays();
            String start = param.getStartTime().substring(0, 10);
            String end = param.getEndTime().substring(0, 10);
//            String upStartTime = DateUtil.getAddOfSubDate(end, 3, -days.intValue() - 1);
            param.setUpStartTime(start + " 00:00:00");
//            param.setStartTime(start);
//            param.setEndTime(endt);
            String upEndTime = DateUtil.getAddOfSubDate(end, 3, 0);
            param.setUpEndTime(end + " 00:00:00");
        }
        VOverviewResult overviewResult = null;
        VOverviewResult upOverviewResult = null;
        List<Integer> linkNum;
        String end = LocalDateTime.parse(param.getEndTime(), pattern).plusSeconds(0).format(pattern);
        param.setEndTime(end);

        if (Objects.nonNull(param.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(param.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                param.setTaskIds(groupTaskIds);
            }else {
                return new VOverviewResult();
            }
        }

        if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
            linkNum = runReportMapper.getLinkNumAll(param);
        } else {//任务
            linkNum = runReportMapper.getProbeTaskNumAll(param);
        }
        if (linkNum.size() > 0) {
            DecimalFormat df = new DecimalFormat("#.00");
            Map<String, Object> map;
            List<Integer> ids = null;
            if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
                ids = runReportMapper.getLinkNum(param);
            } else if (param.getLinkType() == TypeEnum.TYPE3.code()) {//任务
                ids = runReportMapper.getProbeTaskNum(param);//关联链路的任务总数
            }
            if (ids == null){
                ids = new ArrayList<>();
            }
            if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
                map = clickRunReportDao.getLossAndDelay(param, ids);
                ids = runReportMapper.getlinkAll(param);
            } else {//任务
                map = clickRunReportDao.getLossAndDelay(param, ids);
                ids = runReportMapper.getTaskAll(param);
            }
            overviewResult = clickRunReportDao.getLinkOverview(param, ids);
            if (map != null && map.get(DevStatusTypeEnum.lable(0)) != null)
                overviewResult.setDelay(Double.parseDouble(map.get(DevStatusTypeEnum.lable(0)) + ""));
            if (map != null && map.get(DevStatusTypeEnum.lable(1)) != null)
                overviewResult.setLoss(Double.parseDouble(map.get(DevStatusTypeEnum.lable(1)) + ""));
            Long runTime = null;
            if (overviewResult.getBrokenTime() == null) overviewResult.setBrokenTime(0L);
            if (overviewResult.getDegradationTime() == null) overviewResult.setDegradationTime(0L);
            if (map != null && map.get(DevStatusTypeEnum.lable(FIGURE_2)) != null) {
                runTime = Long.parseLong(map.get(DevStatusTypeEnum.lable(FIGURE_2)) + "");
                Long gr = runTime - overviewResult.getBrokenTime() - overviewResult.getDegradationTime();
//                Double good = Double.parseDouble(((gr * 10000) / runTime) + "") / 100;
                Double good = BigDecimal.valueOf(((gr * 10000.0) / runTime)/ 100).setScale(2, RoundingMode.HALF_UP).doubleValue();
                overviewResult.setGoodRate(RateUtils.processRate(good));
                Long ur = runTime - overviewResult.getBrokenTime();
//                Double use = Double.parseDouble(((ur * 10000) / runTime) + "") / 100;
                Double use = BigDecimal.valueOf(((ur * 10000.0) / runTime)/ 100).setScale(2, RoundingMode.HALF_UP).doubleValue();
                overviewResult.setUseRate(RateUtils.processRate(use));
            }
            if (overviewResult.getBrokenTime() == null) overviewResult.setBrokenTime(0L);
            if (overviewResult.getDegradationTime() == null) overviewResult.setDegradationTime(0L);

            //后一周期
            param.setStartTime(param.getUpStartTime());
            param.setEndTime(param.getUpEndTime());
            Map<String, Object> map2 = new HashMap<>(12);
            if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
                map2 = clickRunReportDao.getLossAndDelay(param, null);
            } else {//任务
                map2 = clickRunReportDao.getLossAndDelay(param, null);
            }
            upOverviewResult = clickRunReportDao.getLinkOverview(param, null);
            if (map2 != null && map2.get(DevStatusTypeEnum.lable(0)) != null)
                upOverviewResult.setDelay(Double.parseDouble(map2.get(DevStatusTypeEnum.lable(0)) + ""));
            if (map2 != null && map2.get(DevStatusTypeEnum.lable(1)) != null)
                upOverviewResult.setLoss(Double.parseDouble(map2.get(DevStatusTypeEnum.lable(1)) + ""));
            Long runTime2 = null;
            if (map2 != null && map2.get(DevStatusTypeEnum.lable(FIGURE_2)) != null) {
                runTime2 = Long.parseLong(map2.get(DevStatusTypeEnum.lable(FIGURE_2)) + "");
                if (upOverviewResult.getBrokenTime() == null) upOverviewResult.setBrokenTime(0L);
                if (upOverviewResult.getDegradationTime() == null) upOverviewResult.setDegradationTime(0L);
                Long gr2 = runTime2 - upOverviewResult.getBrokenTime() - upOverviewResult.getDegradationTime();
                Double good2 = Double.parseDouble(((gr2 * 10000) / runTime2) + "") / 100;
                upOverviewResult.setGoodRate(RateUtils.processRate(good2));
                Long ur2 = runTime2 - upOverviewResult.getBrokenTime();
                Double use2 = Double.parseDouble(((ur2 * 10000) / runTime2) + "") / 100;
                upOverviewResult.setUseRate(RateUtils.processRate(use2));
            }
            if (upOverviewResult.getBrokenTime() == null) upOverviewResult.setBrokenTime(0L);
            if (upOverviewResult.getDegradationTime() == null) upOverviewResult.setDegradationTime(0L);

        }
        if (overviewResult == null) {
            overviewResult = new VOverviewResult();
        }
        overviewResult.setLinkNum(Long.parseLong(linkNum.size() + ""));
        if (upOverviewResult != null && overviewResult != null && overviewResult.getDelay() != null && upOverviewResult.getLoss() != null
                && (!Double.isNaN(overviewResult.getDelay())) && (!Double.isNaN(upOverviewResult.getLoss()))
        ) {
            //计算环比
            double delayPercent = getPercent(overviewResult.getDelay(), upOverviewResult.getDelay());
            double lossPercent = getPercent(overviewResult.getLoss(), upOverviewResult.getLoss());
            double goodRatePercent = getPercent(overviewResult.getGoodRate(), upOverviewResult.getGoodRate());
            double useRatePercent = getPercent(overviewResult.getUseRate(), upOverviewResult.getUseRate());
            double cumulativeNumPercent = getPercent(overviewResult.getCumulativeNum() * 1.0, upOverviewResult.getCumulativeNum() * 1.0);
            Long faultLongTime = overviewResult.getFaultLongTime() == null ? 0L : overviewResult.getFaultLongTime();
            Long upFaultLongTime = upOverviewResult.getFaultLongTime() == null ? 0L : upOverviewResult.getFaultLongTime();
            double faultTimePercent = getPercent(faultLongTime * 1.0, upFaultLongTime * 1.0);
            Long avgFaultLongTime = overviewResult.getAvgFaultLongTime() == null ? 0L : overviewResult.getAvgFaultLongTime();
            Long upAvgFaultLongTime = upOverviewResult.getAvgFaultLongTime() == null ? 0L : upOverviewResult.getAvgFaultLongTime();
            double avgFaultTimePercent = getPercent(avgFaultLongTime * 1.0, upAvgFaultLongTime * 1.0);
            overviewResult.setDelayPercent(delayPercent);
            overviewResult.setLossPercent(lossPercent);
            if (goodRatePercent < 0 || useRatePercent < 0)
                log.info(localeMessage.getMessage("pathRun.AGRRILT0AGR") + goodRatePercent + localeMessage.getMessage("pathRun.availability") + useRatePercent + localeMessage.getMessage("pathRun.TQR"));
//            overviewResult.setGoodRatePercent(RateUtils.processRate(goodRatePercent));
//            overviewResult.setUseRatePercent(RateUtils.processRate(useRatePercent));
            overviewResult.setGoodRatePercent(goodRatePercent);
            overviewResult.setUseRatePercent(useRatePercent);
            overviewResult.setFaultTimePercent(faultTimePercent);
            overviewResult.setAvgFaultTimePercent(avgFaultTimePercent);
            overviewResult.setCumulativeNumPercent(cumulativeNumPercent);
        }
        overviewResult.setFaultTime(DateUtil.secondToTime(overviewResult.getFaultLongTime()));
        overviewResult.setAvgFaultTime(DateUtil.secondToTime(overviewResult.getAvgFaultLongTime()));
        return overviewResult;
    }

    private double getPercent(Double curr, Double up) {
        if (curr == null) {
            curr = 0.0;
        }
        if (up == null || up == 0) {
            up = 1.0;
        }
        DecimalFormat f = new DecimalFormat("0.00");
        String s = f.format((curr - up) / up * 100);
        return Double.parseDouble(s);
    }

    @Override
    public Map<String, Object> getLinkPercent(RunReportQuery param) {
        //查询总数
        Map<String, Object> result = new HashMap<>(12);
        List<Integer> ids = null;
        List<Integer> idsAll = null;

        if (Objects.nonNull(param.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(param.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                param.setTaskIds(groupTaskIds);
            }else {
                Map<String, Object> map = new HashMap<>(12);
                map.put("linkNum", 0);
                map.put("normal", 0L);
                map.put("interrupt", 0L);
                map.put("degradation", 0L);
                return map;
            }
        }

        if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
            ids = runReportMapper.getLinkNum(param);
            idsAll = runReportMapper.getLinkNumAll(param);
        } else if (param.getLinkType() == TypeEnum.TYPE3.code()) {//任务
            ids = runReportMapper.getProbeTaskNum(param);//关联链路的任务总数
            idsAll = runReportMapper.getProbeTaskNumAll(param);//关联链路的任务总数
        }
        /*if (ids == null || ids.size() == 0) {
            Map<String, Object> map = new HashMap<>(12);
            map.put("linkNum", idsAll.size() == 0 ? 0L : idsAll.size());
            map.put("normal", 0L);
            map.put("interrupt", 0L);
            map.put("degradation", 0L);
            return map;
        }*/
        if (ids == null){
            ids = new ArrayList<>();
        }
        result.put("linkNum", idsAll.size());
        Integer broMap = null;
        Integer degrMap = null;
        Integer fauMap = null;
        if (param.getLinkType() == TypeEnum.TYPE1.code() || param.getLinkType() == TypeEnum.TYPE2.code()) {
            param.setLinkType(1);
        }
        if (ids.size() > 0) {
            broMap = clickRunReportDao.getLinkBroNum(param, ids, 1);//查询任务中断数
            degrMap = clickRunReportDao.getLinkBroNum(param, ids, 2);//查询任务劣化数
            fauMap = clickRunReportDao.getLinkBroNum(param, ids, null);//计算任务总故障数
        } else {
            broMap = 0;
            degrMap = 0;
            fauMap = 0;
        }
        result.put("degradation", degrMap);
        result.put("interrupt", broMap);
        long linkNum = ids.size();
        long normal = linkNum - (fauMap == null ? 0L : fauMap);
        result.put("normal", normal < 0 ? 0 : normal);
        return result;
    }

    @Override
    public List<Map<String, Object>> getDelayLossTrend(RunReportQuery param) {
        List<String> dateList = new ArrayList<>();
        List<Map<String, Object>> queryData = new ArrayList<Map<String, Object>>();
        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");

        if (param.getDateType() == 1) {
            //进行转换
//            LocalDate date = LocalDate.parse(param.getStartTime(), fmt);
//            LocalDate localDate;
//            if (date.isEqual(LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()))) {
//                localDate = LocalDate.now().minusDays(0);
//            } else {
//                localDate = date.with(TemporalAdjusters.lastDayOfMonth());
//            }
//            param.setEndTime(localDate.format(fmt));
//            //判断是否查询当月
//            String startTime = param.getStartTime();
//            LocalDate now = LocalDate.now();
//            LocalDate with = now.with(TemporalAdjusters.firstDayOfMonth());
//            if (startTime.equals(with.toString())) {
//                dateList = DateUtil.getDateList(param.getStartTime(), now.plusDays(-1).toString());
//            } else {
//                dateList = DateUtil.getDateList(param.getStartTime(), param.getEndTime());
//            }
            dateList = DateUtil.getDateList(param.getStartTime(), param.getEndTime());
        } else if (param.getDateType() == FIGURE_2) {
            dateList = DateUtil.getDateList(param.getStartTime(), param.getEndTime());
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(param.getEndTime() + " 23:59:59");
        } else {
//            if (param.getEndTime() == null || "".equals(param.getEndTime())) {
//                Calendar cal = Calendar.getInstance();
//                cal.add(Calendar.DATE, -1);
//                String yesterday = new SimpleDateFormat("yyyy-MM-dd").format(cal.getTime());
//                param.setEndTime(yesterday);
//            }
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(param.getEndTime() + " 23:59:59");
//            String endTime = param.getEndTime();
//            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
//            LocalDateTime ld = localDateTime.plusSeconds(1);
//            param.setEndTime(ld.format(pattern));
            for (int i = 1; i < FIGURE_25; i++) {
                if (i < 10) {
                    dateList.add("0" + i);
                } else {
                    dateList.add(i + "");
                }
            }
        }
        //获取当前用户的路径与任务
//        List<Map<String,Object>> tasks = runReportMapper.getrunTaskIdAndLink(param);
        List<Integer> ids=null;

        if (Objects.nonNull(param.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(param.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                param.setTaskIds(groupTaskIds);
            }else {
                return this.setDelayLossTime(dateList, queryData);
            }
        }

        if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
            ids = runReportMapper.getLinkNum(param);
        } else if (param.getLinkType() == TypeEnum.TYPE3.code()) {//任务
            ids = runReportMapper.getProbeTaskNum(param);//关联链路的任务总数
        }
        if (ids == null){
            ids = new ArrayList<>();
        }
        if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
            ids = runReportMapper.getlinkAll(param);
        } else {//任务
            ids = runReportMapper.getTaskAll(param);
        }

        if (ids!=null && ids.size() > 0) {
            queryData = clickRunReportDao.getDelayLoss(param, ids);
        }
        return this.setDelayLossTime(dateList, queryData);
    }

    public List<Map<String, Object>> setDelayLossTime(List<String> dateList, List<Map<String, Object>> queryData) {
        //封装数据
        List<Map<String, Object>> result = new ArrayList<>();
        boolean flag = false;
        for (String date : dateList) {
            Map<String, Object> hashMap = new HashMap<>(12);
            hashMap.put("date", date);
            for (Map<String, Object> map : queryData) {
                String dateVal = String.valueOf(map.get("date"));
                if (date.equals(dateVal)) {
                    hashMap.put("delay", map.get("delay"));
                    hashMap.put("loss", map.get("loss"));
                    flag = true;
                }
            }
            if (!flag) {
                hashMap.put("delay", null);
                hashMap.put("loss", null);
            }
            result.add(hashMap);
            flag = false;
        }
        return result;
    }

    @Override
    public List<Map<String, Object>> getGoodRateTrend(RunReportQuery param) {
        List<String> dateList = new ArrayList<>();

        if (param.getDateType() == 1) {
            dateList = DateUtil.getDateList(param.getStartTime(), param.getEndTime());
        } else if (param.getDateType() == FIGURE_2) {
            dateList = DateUtil.getDateList(param.getStartTime(), param.getEndTime());

        } else {
            for (int i = 1; i < FIGURE_25; i++) {
                if (i < 10) {
                    dateList.add("0" + i);
                } else {
                    dateList.add(i + "");
                }
            }

        }
        List<Map<String, Object>> data = new ArrayList<>();
        if (Objects.nonNull(param.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(param.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                param.setTaskIds(groupTaskIds);
            }else {
                return this.setGoodAndUse(dateList, data);
            }
        }

        List<Integer> ids = null;
        if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
            ids = runReportMapper.getLinkNum(param);
        } else if (param.getLinkType() == TypeEnum.TYPE3.code()) {//任务
            ids = runReportMapper.getProbeTaskNum(param);//关联链路的任务总数
        }
        if (ids == null){
            ids = new ArrayList<>();
        }
        if (ids.size() > 0) {
            data = clickRunReportDao.getGoodRate(param, ids);
        }
        //24小时趋势图
        if (param.getDateType().equals(FIGURE_3)) {
            for (int i = 0; i < data.size(); i++) {
                Map<String, Object> item = data.get(i);
                if (item.get("date").equals(24)) {
                    item.put("date", "24");
                } else {
                    if (((Integer) item.get("date")) < 10) {
                        item.put("date", "0" + item.get("date"));
                    } else {
                        item.put("date", "" + item.get("date"));
                    }
                }
            }
        }
        //封装数据
        return this.setGoodAndUse(dateList, data);
    }

    public List<Map<String, Object>> setGoodAndUse(List<String> dateList, List<Map<String, Object>> queryData) {
        //封装数据
        List<Map<String, Object>> result = new ArrayList<>();
        boolean flag = false;
        for (String date : dateList) {
            Map<String, Object> hashMap = new HashMap<>(12);
            hashMap.put("date", date);
            for (Map<String, Object> map : queryData) {
                String dateVal = String.valueOf(map.get("date"));
                Double good = map.get("goodRate") != null ? Double.parseDouble(map.get("goodRate") + "") : 0.0;
                Double use = map.get("useRate") != null ? Double.parseDouble(map.get("useRate") + "") : 0.0;
                if (date.equals(dateVal)) {
                    hashMap.put("goodRate", good < 0 || good > 100 ? 0 : good);
                    hashMap.put("useRate", use < 0 || good > 100 ? 0 : use);
                    flag = true;
                }
            }
            if (!flag) {
                hashMap.put("goodRate", null);
                hashMap.put("useRate", null);
            }
            result.add(hashMap);
            flag = false;
        }
        return result;
    }

    /**
     * 　* @description: 中断或劣化top5
     * 　* @param
     * 　* @return
     * 　* @author
     * 　* @date 2021/10/09 10:30
     */
    @Override
    public List<VReportBrokenResult> getBrokenAndDegradTaskTop(RunReportQuery runReportQuery, Integer eventType) {
        List<VReportBrokenResult> dataList = new ArrayList<VReportBrokenResult>();
//        DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
//        if (runReportQuery.getDateType() == 1) {
//            //进行转换
//            LocalDate date = LocalDate.parse(runReportQuery.getStartTime(), fmt);
//            LocalDate localDate;
//            if (date.isEqual(LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()))) {
//                localDate = LocalDate.now().minusDays(1);
//            } else {
//                localDate = date.with(TemporalAdjusters.lastDayOfMonth());
//            }
//            runReportQuery.setStartTime(runReportQuery.getStartTime() + " 00:00:00");
//            runReportQuery.setEndTime(localDate.toString() + " 23:59:59");
//        } else if (runReportQuery.getDateType() == 2) {
//            runReportQuery.setStartTime(runReportQuery.getStartTime() + " 00:00:00");
//            runReportQuery.setEndTime(runReportQuery.getEndTime() + " 23:59:59");
//        } else {
//            runReportQuery.setStartTime(runReportQuery.getStartTime() + " 00:00:00");
//            runReportQuery.setEndTime(runReportQuery.getEndTime() + " 23:59:59");
//        }
//        String end = LocalDateTime.parse(runReportQuery.getEndTime(), pattern).plusSeconds(1).format(pattern);
//        runReportQuery.setEndTime(end);
        //根据条件获取拨测任务

//        if(tasks.size()==0){
//            return dataList;
//        }
//        List<String> ids = new ArrayList<>();
//        for(int i = 0 ;i<tasks.size();i++){
//            ids.add(tasks.get(i).get("id")+"");
//            if(
//                    ids.size()>1000||
//                    ids.size()==tasks.size()){
//        获取事件及故障中断数据
        /**
         *注意：获取top5中的clickhous数据，没有传ids(防止sql过长报错，分段查影响性能与逻辑复杂)
         * 这里查了500条，包含已删除的任务数据，在下面拼接时进行处理追加
         * 问题：如果top500里面有499条已删除的数据，则处理出来后只能返回1条top5数据，后期讨论处理
         */
        if (Objects.nonNull(runReportQuery.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(runReportQuery.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                runReportQuery.setTaskIds(groupTaskIds);
            }else {
                return dataList;
            }
        }
        if (runReportQuery.getType() == TypeEnum.TYPE1.code()) {//事件
            dataList = clickRunReportDao.getrunBrokenAndDegradTaskTop(null, runReportQuery, eventType, 0);
//                    dataList.addAll(data);
        } else if (runReportQuery.getType() == TypeEnum.TYPE2.code()) {//故障
            dataList = clickRunReportDao.getrunBrokenAndDegradTaskTop(null, runReportQuery, eventType, 1);
//                    dataList.addAll(data);
        }
//                ids = new ArrayList<>();
//            }
//        }
        List<Integer> ids = new ArrayList<>();
        for (VReportBrokenResult vReportBrokenResult : dataList) {
            ids.add(Integer.valueOf(vReportBrokenResult.getTaskId()));
        }
        List<Map<String, Object>> tasks = runReportMapper.getrunTaskIdAndLink(runReportQuery, ids);
        List<VReportBrokenResult> datas = new ArrayList<>();
//    	根据id拼接数据
        for (int i = 0; i < dataList.size(); i++) {
            Boolean exist = false;
            for (int j = 0; j < tasks.size(); j++) {
                String i1 = dataList.get(i).getTaskId();
                String i2 = tasks.get(j).get("id") + "";
                if (i1.equals(i2)) {
                    exist = true;
//                    dataList.get(i).setLinkId(tasks.get(j).get("linkIds"));//当前可能返回多个link怎么解决
                    dataList.get(i).setTaskCode(tasks.get(j).get("tasknum") + "");
                    dataList.get(i).setLinkNum(tasks.get(j).get("linknum") + "");
                    dataList.get(i).setSourceIp(tasks.get(j).get("sourceip") + "");
                    dataList.get(i).setDestIp(tasks.get(j).get("destip") + "");
                    dataList.get(i).setDestName(tasks.get(j).get("destipname") + "");
                    dataList.get(i).setOrgName(tasks.get(j).get("orgname") + "");
                    if (dataList.get(i).getFaultLongTime() <= 0) {
                        dataList.get(i).setFaultTime(localeMessage.getMessage("pathRun.0Seconds"));
                    } else {
                        dataList.get(i).setFaultTime(DateUtil.secondToTime(dataList.get(i).getFaultLongTime()));
                    }
                    datas.add(dataList.get(i));
                    if (datas.size() == 5) {
                        return datas;
                    }
                }
            }
            if (!exist) {
                dataList.remove(dataList.get(i));
                i--;
            }
        }
        return dataList;
    }

    @Override
    public List<VOrgTarget> getLinkDetailList(RunReportQuery param, User user) {
        //1.计算数据时间
//        if (param.getDateType() == 1) {
//            DateTimeFormatter fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd");
//            //进行转换
//            LocalDate date = LocalDate.parse(param.getStartTime(), fmt);
//            LocalDate localDate;
//            if (date.isEqual(LocalDate.now().with(TemporalAdjusters.firstDayOfMonth()))) {
//                localDate = LocalDate.now().minusDays(1);
//            } else {
//                localDate = date.with(TemporalAdjusters.lastDayOfMonth());
//            }
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(localDate.toString() + " 23:59:59");
//        } else {
//            param.setStartTime(param.getStartTime() + " 00:00:00");
//            param.setEndTime(param.getEndTime() + " 23:59:59");
//        }
//        String end = LocalDateTime.parse(param.getEndTime(), pattern).plusSeconds(1).format(pattern);
//        param.setEndTime(end);
//        List<Integer> OrgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(),user);
        //2.获取当前机构下的下级机构

        List<VOrgTarget> childrenOrg = new ArrayList<>();
        if (Objects.nonNull(param.getGroupId())){
            //按分组查询任务id
            List<Integer> groupTaskIds = runReportMapper.getIdByGroupId(param.getGroupId());
            if (!CollectionUtils.isEmpty(groupTaskIds)){
                param.setTaskIds(groupTaskIds);
            }else {
                return childrenOrg;
            }
        }

        int roleRange = user.getRoleRange().intValue();
        if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
            childrenOrg = runReportMapper.findOrgChildrenByOrgId(param.getOrgId() == null ? user.getOrgId() : param.getOrgId(), roleRange);
        }

        //3.获取每个下级机构的数据权限机构ids
        for (VOrgTarget org : childrenOrg) {
            List<Integer> OrgIds = orgQueryService.findChildrenOrgAndDepartById(org.getOrgId(), user);
            param.setOrgIds(OrgIds);
            List<Integer> ids;
            //获取获取监控任务总数，返回数据雏形
            if (param.getLinkType() == TypeEnum.TYPE1.code()) {//路径
                ids = runReportMapper.getlinkAll(param);
                org.setLinkNum(ids.size());
            } else {//任务
                ids = runReportMapper.getTaskAll(param);
                org.setTaskNum(ids.size());
            }
            //
            if (ids.size() == 0) {
                org.setBroCount(0);
                org.setDegrCount(0);
                org.setDegrCount(0);
                org.setBrokenCount(0);
                org.setDegradationCount(0);
                org.setBrokenavg("--");
                org.setDegradationavg("--");
                org.setBroTime("--");
                org.setDegrTime("--");
                org.setGoodRate("--");
                org.setUseRate("--");
                continue;
            }
            //主要处理任务数量太多sql太长报错的问题，每次查询1000个任务
            Integer broNum = 0, dragNum = 0;
            Long times = 0L;
            VOrgTarget vo = new VOrgTarget();
            vo.setBrokenCount(0);
            vo.setDegradationCount(0);
            vo.setBroTimeLong(0L);
            vo.setDegrTimeLong(0L);
            int x = ids.size() % 1000 == 0 ? ids.size() / 1000 : ids.size() / 1000 + 1;
            List<Integer> l;
            for (int i = 0; i < x; i++) {
                if (i == (x - 1)) {
                    l = ids.subList(i * 1000, ids.size());
                } else {
                    l = ids.subList(i * 1000, i * 1000 + 1000);
                }
                //中断次数
                Integer bNum = clickRunReportDao.getLinkBroNum(param, l, 1);
                //劣化次数
                Integer dNum = clickRunReportDao.getLinkBroNum(param, l, 2);
                Long times1 = clickRunReportDao.getTimesByOrg(param, l);
                broNum += (bNum == null ? 0 : bNum);
                dragNum += (dNum == null ? 0 : dNum);
                times += (times1 == null ? 0 : times1);
                VOrgTarget numByOrg = clickRunReportDao.getBroDragTimeNumByOrg(param, l);
                Integer brokenCount = numByOrg.getBrokenCount();
                vo.setBrokenCount(vo.getBrokenCount() + (brokenCount == null ? 0 : brokenCount));
                Integer degradationCount = numByOrg.getDegradationCount();
                vo.setDegradationCount(vo.getDegradationCount() + (degradationCount == null ? 0 : degradationCount));
                Long broTimeLong = numByOrg.getBroTimeLong();
                vo.setBroTimeLong(vo.getBroTimeLong() + (broTimeLong == null ? 0L : broTimeLong));
                Long degrTimeLong = numByOrg.getDegrTimeLong();
                vo.setDegrTimeLong(vo.getDegrTimeLong() + (degrTimeLong == null ? 0L : degrTimeLong));
            }
//            Integer broNum = clickRunReportDao.getBroNumByOrg(param,ids,1);
            org.setBroCount(broNum);
//            //获取劣化任务
//            Integer dragNum = clickRunReportDao.getBroNumByOrg(param,ids,2);
            org.setDegrCount(dragNum);
//            //获取机构运行总时长
//            Long times = clickRunReportDao.getTimesByOrg(param,ids);
//            org.getRunTime(times);
//            //获取机构中断劣化总时长及次数
//            VOrgTarget vo = clickRunReportDao.getBroDragTimeNumByOrg(param,ids);
            org.setBrokenCount(vo.getBrokenCount());
            org.setDegradationCount(vo.getDegradationCount());
            org.setBrokenavg(vo.getBrokenCount() == 0 || vo.getBrokenCount() == null ? "--" : DateUtil.secondToTime(vo.getBroTimeLong() / vo.getBrokenCount()));
            org.setDegradationavg(vo.getDegradationCount() == 0 || vo.getDegradationCount() == null ? "--" : DateUtil.secondToTime(vo.getDegrTimeLong() / vo.getDegradationCount()));
            org.setBroTime(DateUtil.secondToTime(vo.getBroTimeLong()));
            org.setDegrTime(DateUtil.secondToTime(vo.getDegrTimeLong()));
            //优良率,可用率
            Double good = GoodRateUtil.getGoodRate(times, vo.getBroTimeLong(), vo.getDegrTimeLong());
            Double use = GoodRateUtil.getUseRate(times, vo.getBroTimeLong());
            if (good != null && use != null && (good < 0 || use < 0))
                log.info(localeMessage.getMessage("pathRun.AGRRILT0AGR") + good + localeMessage.getMessage("pathRun.availability") + use + localeMessage.getMessage("pathRun.TQRI"));
            org.setGoodRate(times == null || times == 0L ? "--" : RateUtils.processRate(good + ""));
            org.setUseRate(times == null || times == 0L ? "--" : RateUtils.processRate(use + ""));
        }
        return childrenOrg;
    }

    private Integer saveAandBint(Integer a, Integer b) {
        if (a == null) a = 0;
        if (b == null) b = 0;
        return a + b;
    }

    private Long saveAandBlong(Long a, Long b) {
        if (a == null) a = 0L;
        if (b == null) b = 0L;
        return a + b;
    }

}
