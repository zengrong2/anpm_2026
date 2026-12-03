package com.wdkj.plugs.wifi.service.impl;

import cn.hutool.core.util.PageUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.bo.WifiAnalysisPageQuery;
import com.wdkj.plugs.model.bo.WifiAnalysisProportionQuery;
import com.wdkj.plugs.model.check.WifiAnalysisParamCheck;
import com.wdkj.plugs.model.po.WifiAnalysisBatchDelete;
import com.wdkj.plugs.model.po.WifiCheckReportDetailsPO;
import com.wdkj.plugs.model.po.WifiCheckReportDetailsQuery;
import com.wdkj.plugs.model.po.WifiReportRecordInfo;
import com.wdkj.plugs.model.to.WifiCheckReportDetailsData;
import com.wdkj.plugs.model.to.WifiReportRecordInfoResult;
import com.wdkj.plugs.model.vo.WifiCheckReportDetailsCreateVo;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortFieldEnum;
import com.wdkj.plugs.utils.enu.wifi.WifiAnalysisSortModeEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.sysparam.SysDataTableParam;
import com.wdkj.plugs.utils.wifi.WifiCalculationProportionObject;
import com.wdkj.plugs.utils.wifi.WifiReportUtils;
import com.wdkj.plugs.wifi.adapter.WifiAnalysisAdapter;
import com.wdkj.plugs.wifi.constant.WfiConstant;
import com.wdkj.plugs.wifi.dao.mysql.WifiCheckReportDetailsMapper;
import com.wdkj.plugs.wifi.dto.WifiAnalysisSortDTO;
import com.wdkj.plugs.wifi.service.IWifiAnalysisService;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.rmi.ServerException;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/15
 * 描述：
 */
@Service
public class WifiAnalysisServiceImpl implements IWifiAnalysisService {

    private static Logger log = LoggerFactory.getLogger(WifiAnalysisServiceImpl.class);

    @Resource
    private WifiCheckReportDetailsMapper wifiCheckReportDetailsMapper;
    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private WifiAnalysisAdapter wifiAnalysisAdapter;

    private static final Integer KEYWORD_MAX_LENGTH = 20;

    private WifiCheckReportDetailsQuery createQueryItem(User user, WifiAnalysisProportionQuery request) {
        // 构建查询参数
        WifiCheckReportDetailsQuery query = new WifiCheckReportDetailsQuery();
        BeanUtils.copyProperties(request, query);
        query.setProblemStatistics(request.toProblemStatisticsState());
        if (Objects.nonNull(request.getOrgId())) {
            query.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(request.getOrgId(), user));
        } else {
            query.setOrgIds(queryOrgByTree(user));
        }
        if (StringUtils.isNotEmpty(request.getStartTime())) {
            query.setStartTimeGtEq(DateUtil.formatTime(request.getStartTime(), DateUtil.YYYYMMDDHHMMSS).getTime());
        }
        if (StringUtils.isNotEmpty(request.getEndTime())) {
            query.setStartTimeLtEq(DateUtil.formatTime(request.getEndTime(), DateUtil.YYYYMMDDHHMMSS).getTime());
        }

        query.setStart_time(request.getStartTime());
        query.setEnd_time(request.getEndTime());
        return query;
    }


    private void validateParam(WifiAnalysisProportionQuery query) throws Exception {

        String error = "";
        if (org.apache.commons.lang3.StringUtils.isNotBlank(query.getKeyword())) {
            error = CheckParamsUtils.sqlOrHtmlFilter(query.getKeyword(), EnumTypeHandleUtils.getMessage("nodeQuality.Keywords"));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(error)) {
                throw new ServerException(error);
            }
            if (query.getKeyword().length() > KEYWORD_MAX_LENGTH) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("wifi.PETCK"));
            }
        }

        if (Objects.nonNull(query.getOrgId())) {
            error = CheckParamsUtils.intFilter(String.valueOf(query.getOrgId()), EnumTypeHandleUtils.getMessage("alarmDegradationPath.mechanism"));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(error)) {
                throw new ServerException(error);
            }

            Org org = orgQueryService.findOrgById(query.getOrgId());
            if (org == null) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("checkoutReport.PETCO"));
            }
        }


        if (Objects.nonNull(query.getProblemStatisticsState())) {
            if (query.getProblemStatisticsState() < 0 || query.getProblemStatisticsState() > 1) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("wifi.PETCDQ"));
            }
        }

        Date startTime = null, endTime = null;
        if (org.apache.commons.lang3.StringUtils.isNotBlank(query.getStartTime())) {
            try {
                startTime = DateUtil.formatTime(query.getStartTime(), DateUtil.YYYYMMDDHHMMSS);
            } catch (Exception e) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("backup.PETCST"));
            }
            if (startTime.compareTo(new Date()) > 0) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("wifi.TSTCBGTTCT"));
            }
        }

        if (org.apache.commons.lang3.StringUtils.isNotBlank(query.getEndTime())) {
            try {
                endTime = DateUtil.formatTime(query.getEndTime(), DateUtil.YYYYMMDDHHMMSS);
            } catch (Exception e) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("backup.PETCET"));
            }
        }

        if (startTime == null && endTime != null) {
            throw new ServerException(EnumTypeHandleUtils.getMessage("backup.PleaseEnterStart"));
        }

        if (startTime != null && endTime == null) {
            throw new ServerException(EnumTypeHandleUtils.getMessage("backup.PleaseEnterEnd"));
        }


        if (startTime != null && endTime != null) {
            if (startTime.compareTo(endTime) > 0) {
                throw new ServerException(EnumTypeHandleUtils.getMessage("backup.PETCST"));
            }
        }
    }

    @Override
    public PageList<WifiAnalysisVO> pageSortList(User user, WifiAnalysisPageQuery req) throws Exception {
        validateParam(req);
        // 构建查询参数
        WifiCheckReportDetailsQuery query = createQueryItem(user, req);

        int totalCount = wifiCheckReportDetailsMapper.countBySelective(query);
        if (totalCount <= 0) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
        }
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        Map<String, String> userExperience = new HashMap<>();
        if (languageEnum.getCode() == 2) {
            userExperience = getWifiUserExperienceEn();
        } else {
            userExperience = getWifiUserExperience();
        }
        if (CollectionUtils.isEmpty(userExperience)) {
            log.info(EnumTypeHandleUtils.getMessage("wifi.TUEPPINCPCIIS"));
            return new PageList(Collections.EMPTY_LIST, new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
        }
        int totalPage = PageUtil.totalPage(totalCount, WfiConstant.PAGE_SIZE);
        PageBounds pageBounds = null;
        List<WifiAnalysisVO> result = new LinkedList<>();
        for (int pageIndex = 0; pageIndex < totalPage; pageIndex++) {
            pageBounds = new PageBounds(pageIndex + 1, WfiConstant.PAGE_SIZE);
            PageList<WifiCheckReportDetailsPO> page = wifiCheckReportDetailsMapper.selectBySelective(query, pageBounds);
            if (!CollectionUtils.isEmpty(page)) {
                result.addAll(getWifiAnalysisData(page, req, userExperience));
            }
        }
        // 重新复制
        totalCount = result.size();
        if (CollectionUtils.isEmpty(result)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
        }
        if (Objects.isNull(req.getField())) {
            req.setField(WifiAnalysisSortFieldEnum.START_TIME.getCode());
            req.setSort(WifiAnalysisSortModeEnum.DESC.getCode());
        }
        WifiAnalysisSortDTO sortDTO = new WifiAnalysisSortDTO();
        sortDTO.setDatas(result);
        sortDTO.setField(req.getField());
        sortDTO.setSort(req.getSort());
        wifiAnalysisAdapter.getSortHandler(WifiAnalysisSortFieldEnum.of(req.getField())).doHandler(sortDTO);
        List<List<WifiAnalysisVO>> partition = Lists.partition(result, req.getPageSize());
        if (CollectionUtils.isEmpty(partition)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
        }
        if (req.getPageNo() > partition.size()) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
        }
        return new PageList(partition.get(req.getPageNo() - 1), new Paginator(req.getPageNo(), req.getPageSize(), totalCount));
    }

    private List<Integer> queryOrgByTree(User user) {
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        if (!CollectionUtils.isEmpty(orgIds)) {
            return orgIds;
        }
        return Lists.newArrayList(WfiConstant.DEFAULT_ORG_ID);
    }


    private List<WifiAnalysisVO> getWifiAnalysisData(PageList<WifiCheckReportDetailsPO> page, WifiAnalysisPageQuery request, Map<String, String> userExperience) {
        List<WifiAnalysisVO> result = new LinkedList<>();
        Map<Integer, String> orgCache = new LinkedHashMap<>();
        for (WifiCheckReportDetailsPO details : page) {
            WifiCheckReportDetailsCreateVo detailsVo = WifiAnalysisParamCheck.toWifiCheckReportDetailsCreateVoByStr(details.getExtData());
            if (Objects.isNull(detailsVo)) {
                continue;
            }
            List<WifiCheckReportDetailsCreateVo.WifiTestsVo> wifiTests = detailsVo.getWifiTests();
            for (WifiCheckReportDetailsCreateVo.WifiTestsVo wifiTest : wifiTests) {
                List<WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo> testPoints = wifiTest.getTestPoints();
                for (WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo testPoint : testPoints) {
                    int statistics = WifiAnalysisParamCheck.matchingCondition(wifiTest, testPoint, request.getKeyword(), request.toProblemStatisticsState());
                    if (statistics < 0) {
                        continue;
                    }
                    WifiAnalysisVO wifiAnalysisVO = new WifiAnalysisVO();
                    BeanUtils.copyProperties(testPoint, wifiAnalysisVO);

                    wifiAnalysisVO.setUuid(testPoint.getUuid());
                    wifiAnalysisVO.setOrgId(details.getOrgId());
                    wifiAnalysisVO.setId(details.getId());
                    wifiAnalysisVO.setSsid(wifiTest.getSsid());
                    wifiAnalysisVO.setStartTime(detailsVo.getStartTime());
                    wifiAnalysisVO.setEndTime(detailsVo.getEndTime());
                    WifiReportUtils.WifiDataProposal dealType = WifiReportUtils.getWifiDealType(wifiTest.getDeal());
                    if (Objects.nonNull(dealType)) {
                        wifiAnalysisVO.setDeal(dealType.getLevel());
                    }
                    if (Objects.nonNull(testPoint.getLatency())) {
                        if (!WifiReportUtils.isInvalidValue(testPoint.getLatency())) {
                            wifiAnalysisVO.setLatency(testPoint.getLatency().setScale(2, RoundingMode.HALF_UP));
                        }

                    }
                    if (Objects.nonNull(testPoint.getLinkSpeed())) {
                        if (!WifiReportUtils.isInvalidValue(testPoint.getLinkSpeed())) {
                            wifiAnalysisVO.setLinkSpeed(testPoint.getLinkSpeed().setScale(2, RoundingMode.HALF_UP));
                        }

                    }
                    wifiAnalysisVO.setDateTime(DateUtil.timeStampToDateStr(detailsVo.getStartTime(), DateUtil.YYYYMMDDHHMMSS));
                    wifiAnalysisVO.setCreateTime(DateUtil.formatTime(details.getCreateTime(), DateUtil.YYYYMMDDHHMMSS));
                    wifiAnalysisVO.setCreateDate(details.getCreateTime());

                    String orgName = orgCache.get(details.getOrgId());
                    if (org.apache.commons.lang3.StringUtils.isBlank(orgName)) {
                        Org org = orgQueryService.findOrgById(details.getOrgId());
                        if (Objects.nonNull(org)) {
                            orgName = org.getOrgName();
                        }
                        orgCache.put(details.getOrgId(), orgName);
                    }
                    wifiAnalysisVO.setOrgName(orgName);

                    // 内网
                    WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo.LanSpeedVo lanSpeed = testPoint.getLanSpeed();
                    if (Objects.nonNull(lanSpeed)) {
                        if (!WifiReportUtils.isInvalidValueWithInternetSpeed(lanSpeed.getUpAvgSpeed())) {
                            wifiAnalysisVO.setIntranetUpAvgSpeed(WifiReportUtils.toMbps(Long.valueOf(lanSpeed.getUpAvgSpeed())));
                        }

                        if (!WifiReportUtils.isInvalidValueWithInternetSpeed(lanSpeed.getDownAvgSpeed())) {
                            wifiAnalysisVO.setIntranetDownAvgSpeed(WifiReportUtils.toMbps(Long.valueOf(lanSpeed.getDownAvgSpeed())));
                        }
                    }
                    // 计算评分要用到这个数据
                    Integer downAvgSpeed = testPoint.getDownAvgSpeed();
                    Integer upAvgSpeed = testPoint.getUpAvgSpeed();
                    // 外网
                    Integer oldUpAvgSpeed = testPoint.getOldUpAvgSpeed();
                    if (!WifiReportUtils.isInvalidValue(oldUpAvgSpeed)) {
                        wifiAnalysisVO.setUpAvgSpeed(WifiReportUtils.toMbps(Long.valueOf(oldUpAvgSpeed)));
                    }
                    Integer oldDownAvgSpeed = testPoint.getOldDownAvgSpeed();
                    if (!WifiReportUtils.isInvalidValue(oldDownAvgSpeed)) {
                        wifiAnalysisVO.setDownAvgSpeed(WifiReportUtils.toMbps(Long.valueOf(oldDownAvgSpeed)));
                    }
                    if (org.apache.commons.lang3.StringUtils.isNotBlank(testPoint.getPhoto())) {
                        wifiAnalysisVO.setHasImageState(1);
                    }
                    wifiAnalysisVO.setFrequencyBand(WifiReportUtils.getWifiFrequencyBand(testPoint.getIs5G(), testPoint.getIs24G()));
                    wifiAnalysisVO.setProblemStatistics(statistics);
                    // 获取最新的数据
                    BigDecimal recordScore = WifiReportUtils.calculateRecordScore(downAvgSpeed, testPoint.getLatency());
                    if (Objects.nonNull(recordScore)) {
                        wifiAnalysisVO.setRecordScore(recordScore);
                        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
                        if (LanguageEnum.ENGLISH.equals(languageEnum)) {
                            wifiAnalysisVO.setRecordScoreLevel(WifiReportUtils.getWifiReportLevelLanguageEn(WifiReportUtils.getWifiReportLevelEn(userExperience, recordScore)));
                        } else {
                            wifiAnalysisVO.setRecordScoreLevel(WifiReportUtils.getWifiReportLevelLanguage(WifiReportUtils.getWifiReportLevel(userExperience, recordScore)));
                        }
                    }

                    result.add(wifiAnalysisVO);
                }
            }
        }
        return result;
    }


    @Override
    public List findWifiRecordProportion(User user, WifiAnalysisProportionQuery req) throws Exception {
        validateParam(req);
        // 构建查询参数
        WifiCheckReportDetailsQuery query = createQueryItem(user, req);

        Map<String, String> userExperience = getWifiUserExperience();
        if (CollectionUtils.isEmpty(userExperience)) {
            log.info(EnumTypeHandleUtils.getMessage("wifi.TUEPPINCPCIIS"));
            return Collections.EMPTY_LIST;
        }
        int count = wifiCheckReportDetailsMapper.countBySelective(query);
        if (count <= 0) {
            WifiCalculationProportionObject wifiCalculationProportionObject = new WifiCalculationProportionObject(userExperience, Collections.EMPTY_LIST);
            List<WifiCalculationProportionObject.PieChartData> userExperienceLevel = wifiCalculationProportionObject.getDefaultUserExperienceLevel();
            if (!CollectionUtils.isEmpty(userExperienceLevel)) {
                return chartData(userExperienceLevel);
            }
        }
        // 所有的数据数据
        List<WifiCalculationProportionObject.WifiCalculationProportion> result = new LinkedList<>();
        int totalPage = PageUtil.totalPage(count, WfiConstant.PAGE_SIZE);
        for (int pageNumber = 0; pageNumber < totalPage; pageNumber++) {
            PageBounds pageBounds = new PageBounds(pageNumber + 1, WfiConstant.PAGE_SIZE);
            PageList<WifiCheckReportDetailsPO> pageList = wifiCheckReportDetailsMapper.selectExtDateBySelective(query, pageBounds);
            if (!CollectionUtils.isEmpty(pageList)) {
                // 转换
                for (WifiCheckReportDetailsPO detailsPO : pageList) {
                    List<WifiCalculationProportionObject.WifiCalculationProportion> detailsDTO =
                            WifiAnalysisParamCheck.createWifiCheckReportDetailsDTO(detailsPO, req.getKeyword(), req.toProblemStatisticsState());
                    if (!detailsDTO.isEmpty()) {
                        result.addAll(detailsDTO);
                    }
                }
            }
        }
        WifiCalculationProportionObject wifiCalculationProportionObject = new WifiCalculationProportionObject(userExperience, result);
        List<WifiCalculationProportionObject.PieChartData> userExperienceLevel = wifiCalculationProportionObject.getUserExperienceLevel();
        // '优' , '良' ,'中' , '差' 排序
        if (!CollectionUtils.isEmpty(userExperienceLevel)) {
            return chartData(userExperienceLevel);
        }

        return userExperienceLevel;
    }

    private List<WifiCalculationProportionObject.PieChartData> chartData(List<WifiCalculationProportionObject.PieChartData> userExperienceLevel) {
        List<WifiCalculationProportionObject.PieChartData> chartData = new ArrayList<>(4);
        WifiCalculationProportionObject.PieChartData pieChart =
                userExperienceLevel.stream().filter(pieChartData -> WifiReportUtils.getWifiGood().equals(pieChartData.getLabel())).findFirst().orElse(null);
        if (Objects.nonNull(pieChart)) {
            pieChart.setLabel(WifiReportUtils.WifiUserExperienceEnum.WIFI_USER_EXPERIENCE_GOOD.getLabel());
            chartData.add(pieChart);
        }
        pieChart = userExperienceLevel.stream().filter(pieChartData -> WifiReportUtils.getWifiFairly().equals(pieChartData.getLabel())).findFirst().orElse(null);
        if (Objects.nonNull(pieChart)) {
            pieChart.setLabel(WifiReportUtils.WifiUserExperienceEnum.WIFI_USER_EXPERIENCE_FAIRLY.getLabel());
            chartData.add(pieChart);
        }
        pieChart = userExperienceLevel.stream().filter(pieChartData -> WifiReportUtils.getWifiCommonly().equals(pieChartData.getLabel())).findFirst().orElse(null);
        if (Objects.nonNull(pieChart)) {
            pieChart.setLabel(WifiReportUtils.WifiUserExperienceEnum.WIFI_USER_EXPERIENCE_COMMONLY.getLabel());
            chartData.add(pieChart);
        }
        pieChart = userExperienceLevel.stream().filter(pieChartData -> WifiReportUtils.getWifiBad().equals(pieChartData.getLabel())).findFirst().orElse(null);
        if (Objects.nonNull(pieChart)) {
            pieChart.setLabel(WifiReportUtils.WifiUserExperienceEnum.WIFI_USER_EXPERIENCE_BAD.getLabel());
            chartData.add(pieChart);
        }
        return chartData;
    }


    private Map<String, String> getWifiUserExperience() {
        Map<String, String> result = new HashMap<>(12);
        List<DataTable> list = queryDataTable();
        for (DataTable code : list) {
            result.put(code.getLable(), code.getValue());
        }
        return result;
    }

    private Map<String, String> getWifiUserExperienceEn() {
        Map<String, String> result = new HashMap<>(12);
        List<DataTable> list = queryDataTableEn();
        for (DataTable code : list) {
            result.put(code.getLable(), code.getValue());
        }
        return result;
    }


    @Override
//    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DATA_TABLE_MANAGE)
    public List<DataTable> queryDataTable() {
        return wifiCheckReportDetailsMapper.getParamListByKey(SysDataTableParam.WIFI_EXPERIENCE_LEVEL_KEY);
    }

    @Override
//    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DATA_TABLE_MANAGE)
    public List<DataTable> queryDataTableEn() {
        return wifiCheckReportDetailsMapper.getParamListByKeyEn(SysDataTableParam.WIFI_EXPERIENCE_LEVEL_KEY);
    }

    @Override
    public List<WifiReportRecordInfo> findById(Integer id, String uuid) {
        WifiCheckReportDetailsPO detailsPO = wifiCheckReportDetailsMapper.selectByPrimaryKey(id);
        if (Objects.isNull(detailsPO)) {
            throw new RuntimeException(EnumTypeHandleUtils.getMessage("backup.DataDoesNotExist"));
        }
        WifiCheckReportDetailsCreateVo vo = WifiAnalysisParamCheck.toWifiCheckReportDetailsCreateVoByStr(detailsPO.getExtData());
        if (Objects.isNull(vo)) {
            return Collections.EMPTY_LIST;
        }

        List<WifiCheckReportDetailsCreateVo.WifiTestsVo> wifiTests = vo.getWifiTests();
        if (CollectionUtils.isEmpty(wifiTests)) {
            return Collections.EMPTY_LIST;
        }
        List<WifiCheckReportDetailsData> result = new LinkedList<>();
        for (WifiCheckReportDetailsCreateVo.WifiTestsVo wifiTest : wifiTests) {
            result.addAll(WifiAnalysisParamCheck.toWifiCheckReportDetailsData(vo, wifiTest, uuid));
        }
        if (!CollectionUtils.isEmpty(result)) {
            return result.stream().map(detailsData -> {
                WifiReportRecordInfoResult infoResult = new WifiReportRecordInfoResult(detailsData);
                WifiReportRecordInfo wifiReportRecordInfo = infoResult.getWifiReportRecordInfo();
                infoResult.languageData(wifiReportRecordInfo);
                return wifiReportRecordInfo;
            }).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id, String uuid) {
        WifiCheckReportDetailsPO detailsPO = wifiCheckReportDetailsMapper.selectByPrimaryKey(id);
        if (Objects.isNull(detailsPO)) {
            throw new RuntimeException(EnumTypeHandleUtils.getMessage("backup.DataDoesNotExist"));
        }
        WifiCheckReportDetailsCreateVo vo = WifiAnalysisParamCheck.toWifiCheckReportDetailsCreateVoByStr(detailsPO.getExtData());
        if (Objects.isNull(vo)) {
            return;
        }

        List<WifiCheckReportDetailsCreateVo.WifiTestsVo> wifiTests = vo.getWifiTests();
        if (CollectionUtils.isEmpty(wifiTests)) {
            return;
        }
        List<WifiCheckReportDetailsCreateVo.WifiTestsVo> result = new LinkedList<>();

        long existsFlag = 0;

        for (WifiCheckReportDetailsCreateVo.WifiTestsVo wifiTest : wifiTests) {
            List<WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo> testPoints = wifiTest.getTestPoints();
            if (CollectionUtils.isEmpty(testPoints)) {
                continue;
            }
            long count = testPoints.stream().filter(testPoint -> org.apache.commons.lang3.StringUtils.equalsIgnoreCase(uuid, testPoint.getUuid())).count();
            existsFlag += count;
            List<WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo> testPoIntegersVos =
                    testPoints.stream().filter(testPoint -> !org.apache.commons.lang3.StringUtils.equalsIgnoreCase(uuid, testPoint.getUuid())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(testPoIntegersVos)) {
                wifiTest.setTestPoints(testPoIntegersVos);
                result.add(wifiTest);
            }
        }
        if (!CollectionUtils.isEmpty(result)) {
            WifiCheckReportDetailsPO checkReportDetailsPO = new WifiCheckReportDetailsPO();
            checkReportDetailsPO.setId(detailsPO.getId());
            checkReportDetailsPO.setExtData(JsonUtils.obj2json(vo));
            wifiCheckReportDetailsMapper.updateByPrimaryKeyBySelective(checkReportDetailsPO);
        } else {
            // 有可能只有一条数据，删除后，直接删除整条数据
            if (existsFlag > 0) {
                wifiCheckReportDetailsMapper.deleteByPrimaryKey(Lists.newArrayList(detailsPO.getId()));
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDelete(List<WifiAnalysisBatchDelete> wifiAnalysisBatchDeletes) {
        for (WifiAnalysisBatchDelete wifiAnalysisBatchDelete:wifiAnalysisBatchDeletes) {
            delete(wifiAnalysisBatchDelete.getId(), wifiAnalysisBatchDelete.getUuid());
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateWifi() {
        // 设置参数
        WifiCheckReportDetailsQuery query = new WifiCheckReportDetailsQuery();
        int count = wifiCheckReportDetailsMapper.countBySelective(query);
        if (count <= 0) {
            return;
        }
        int totalPage = PageUtil.totalPage(count, WfiConstant.PAGE_SIZE);
        List<WifiCheckReportDetailsPO> detailsPOS = new LinkedList<>();
        for (int index = 0; index < totalPage; index++) {
            PageBounds pageBounds = new PageBounds(index + 1, WfiConstant.PAGE_SIZE);
            PageList<WifiCheckReportDetailsPO> page = wifiCheckReportDetailsMapper.selectBySelective(query, pageBounds);
            if (!CollectionUtils.isEmpty(page)) {
                for (WifiCheckReportDetailsPO detailsPO : page) {
                    WifiCheckReportDetailsCreateVo detailsVo = JsonUtils.json2pojo(detailsPO.getExtData(), WifiCheckReportDetailsCreateVo.class);
                    List<WifiCheckReportDetailsCreateVo.WifiTestsVo> wifiTests = detailsVo.getWifiTests();
                    for (WifiCheckReportDetailsCreateVo.WifiTestsVo wifiTest : wifiTests) {
                        List<WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo> testPoints = wifiTest.getTestPoints();
                        for (WifiCheckReportDetailsCreateVo.WifiTestsVo.TestPoIntegersVo testPoint : testPoints) {
                            WifiCheckReportDetailsPO po = new WifiCheckReportDetailsPO();
                            po.setId(detailsPO.getId());
                            po.setRoomNum(testPoint.getRoomNum());
                            po.setPointName(testPoint.getPointName());
                            po.setSsid(wifiTest.getSsid());
                            detailsPOS.add(po);
                        }
                    }
                }
            }
            if (!detailsPOS.isEmpty()) {
                for (WifiCheckReportDetailsPO detailsPO : detailsPOS) {
                    wifiCheckReportDetailsMapper.updateByPrimaryKeyBySelective(detailsPO);
                }
            }
        }
    }
}

