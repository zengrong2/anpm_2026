package com.wdkj.plugs.alarm.degradation.path.service.impl;

import cn.hutool.core.util.PageUtil;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.alarm.degradation.path.dao.click.GenerateReportClickMapper;
import com.wdkj.plugs.alarm.degradation.path.dao.click.IClickTrendAnalysisDao;
import com.wdkj.plugs.alarm.degradation.path.dao.mysql.GenerateReportMapper;
import com.wdkj.plugs.alarm.degradation.path.dao.mysql.GenerateReportSpecialMapper;
import com.wdkj.plugs.alarm.degradation.path.dao.mysql.GenerateReportWifiMapper;
import com.wdkj.plugs.alarm.degradation.path.dao.mysql.ITrendAnalysisDataDao;
import com.wdkj.plugs.alarm.degradation.path.service.GenerateReportService;
import com.wdkj.plugs.alarm.degradation.path.utils.FileUtils;
import com.wdkj.plugs.alarm.degradation.path.utils.ImageUtils;
import com.wdkj.plugs.alarm.degradation.path.utils.PPTUtils;
import com.wdkj.plugs.alarm.degradation.path.utils.WordUtils;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.bo.TrendRequestQuery;
import com.wdkj.plugs.model.bo.WifiProblemDataObject;
import com.wdkj.plugs.model.bo.analysis.*;
import com.wdkj.plugs.model.bo.device.NodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.VirtualHostNodeQuery;
import com.wdkj.plugs.model.check.WifiAnalysisParamCheck;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.SpecialRepeatDialInterval;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.to.WifiCheckReportDetailsData;
import com.wdkj.plugs.model.to.WifiReportRecordInfoResult;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.AlarmTypeEnum;
import com.wdkj.plugs.utils.enu.DataSourceEnum;
import com.wdkj.plugs.utils.enu.DataTypeEnum;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.sysparam.SysDataTableParam;
import com.wdkj.plugs.utils.trend.TrendUtils;
import com.wdkj.plugs.utils.wifi.WifiCalculationProportionObject;
import com.wdkj.plugs.utils.wifi.WifiReportUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.xslf.usermodel.XMLSlideShow;
import org.apache.poi.xwpf.usermodel.XWPFDocument;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.ConcurrentSkipListMap;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
@Transactional(rollbackFor = Exception.class)
public class GenerateReportServiceImpl implements GenerateReportService {
    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Resource
    private InternationalizationControlService internationalizationControlService;

    private static Logger logger = LoggerFactory.getLogger(GenerateReportServiceImpl.class);

    private static final String topologyBoxTemplate = "<div class=\"topology-box\"><div class=\"icon-text\"><i class=\"${iconClass} i-margin\"></i><div class=\"text\">${srcIp}</div><div title=\"${srcFlag}\" class=\"text fontHidden\">  ${srcFlag} </div></div>";


    private String dialTips = null;

    private String repeatTips = null;

    private String specialTips = null;

    private String dialGroupTips = null;

    private String wifiTips = null;

    //初始化图片缩放配置
    private static final ImageConfigData distConfig = new ImageConfigData(300, 500, .7);

    private static final ImageConfigData pptDistConfig = new ImageConfigData(300, 500, .5);

    private static final ImageConfigData alarmConfig = new ImageConfigData(740, 1584, .30);

    private static final ImageConfigData pptAlarmConfig = new ImageConfigData(740, 1584, .45);

    private static final ImageConfigData alarmFlowConfig = new ImageConfigData(1090, 1584, .30);

    private static final ImageConfigData pptAlarmFlowConfig = new ImageConfigData(1090, 1584, .30);

    private static final String lineBoxTemplate = "<div class=\"line-box\"><div class=\"text delay\"><span style=\"color:${lineColor}\"> ${delay} </span></div><div style = \"border: 1px solid ${lineColor}\" class=\"line\"></div>${breakLine}<div class=\"text loss\"><span style=\"display:block;color:${lineColor}\"> ${loss} </span><span style=\"color:${lineColor}\"> ${specialFlag} </span></div><div style=\"color: rgb(255, 255, 255) !important; height: 5px;\"> false false</div></div></div>";

    private static final String breakLine = "<div class=\"icon-error\"></div>";

    private static final int caseCount = 6;

    private static final int QUERY_PAGE_SIZE = 100;

    @Value("${server.report.template-path}")
    public String templatePath;

    @Value("${server.report.target-path}")
    public String targetPath;

    @Value("${server.report.tool-path}")
    public String toolPath;

    @Autowired
    private ITrendAnalysisDataDao trendMapperDataDao;

    @Autowired
    private IClickTrendAnalysisDao clickTrendAnalysisDao;

    @Resource
    private TrendAnalysisRestTemplateAware trendAnalysisRestTemplateAware;

    private String templateDocPath = templatePath + "template.docx";//模板文件路径

    private String templatePPTPath = templatePath + "template.pptx";//模板文件路径

    private String templateHtmlPath = templatePath + "html" + File.separator;

    private String templateBMapPath = templateHtmlPath + "bmap";

    private String templateSpecialPath = templateHtmlPath + "special";

    private String templateAlarmListPath = templateHtmlPath + "alarmList";

    private String templateAlarmFlowListPath = templateHtmlPath + "alarmFlowList";

    //拨测任务信息
    private List<String> dialTaskInfoTableHead = null;

    //专线任务信息
    private List<String> specialTaskInfoTableHead = null;

    //中继任务信息
    private List<String> repeatTaskInfoTableHead = null;

    //wifi任务信息
    private List<String> wifiInfoTableHead = null;

    //拨测中断top10
    private List<String> dialBrokenTopHead = null;

    //拨测丢包劣化top10
    private List<String> dialPackTopHead = null;

    //拨测时延劣化top10
    private List<String> dialDelayTopHead = null;

    //拨测复合质差
    private List<String> dialCompoundTopHead = null;

    //链路质差top10
    private List<String> linkCompoundTopHead = null;

    //中继中断top10
    private List<String> repeatBrokenTopHead = null;

    //中继丢包劣化top10
    private List<String> repeatPackTopHead = null;

    //中继时延劣化top10
    private List<String> repeatDelayTopHead = null;

    //中继复合质差top10
    private List<String> repeatCompoundTopHead = null;

    //专线中断top10
    private List<String> specialBrokenTopHead = null;

    //专线丢包top10
    private List<String> specialPackTopHead = null;

    //专线时延top10
    private List<String> specialDelayTopHead = null;

    //专线复合质差top10
    private List<String> specialCompoundTopHead = null;

    //专线流量top10
    private List<String> specialFlowTopHead = null;

    //wifi质差TOP10
    private List<String> wifiAnalysisTopHead = null;

    //wifi问题项分析
    private List<String> wifiProblemTopHead = null;

    //分组统计列表
    private List<String> groupInfoHead = null;

    @Autowired
    private GenerateReportClickMapper generateReportClickMapper;

    @Autowired
    private GenerateReportMapper generateReportMapper;

    @Resource
    private GenerateReportWifiMapper generateReportWifiMapper;

    @Resource
    private IOrgQueryService orgQueryService;

    @Resource
    private GenerateReportSpecialMapper generateReportSpecialMapper;

    private SimpleDateFormat sdf = null;

    private String targetPathStr;

    private void init() {
        sdf = new SimpleDateFormat("yyyy/MM/dd");
        dialTips = localeMessage.getMessage("analysis.N5MTALAPCTSFM");

        repeatTips = localeMessage.getMessage("analysis.N5RALAPCTSFM");

        specialTips = localeMessage.getMessage("analysis.N5DLALAPCTSFM");

        dialGroupTips = localeMessage.getMessage("analysis.N1GALAPCTSFM");

        wifiTips = localeMessage.getMessage("analysis.N5PALAPCTSFM");

        //拨测任务信息
        dialTaskInfoTableHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.mechanism"), localeMessage.getMessage("analysis.Group"), localeMessage.getMessage("alarmDegradationPath.TargetIP"), localeMessage.getMessage("alarmDegradationPath.targetName"), localeMessage.getMessage("analysis.targetType"));

        //专线任务信息
        specialTaskInfoTableHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.Operator"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.AII"), localeMessage.getMessage("analysis.ZsideInternet"));

        //中继任务信息
        repeatTaskInfoTableHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.mechanism"), localeMessage.getMessage("analysis.LocalDeviceName"), localeMessage.getMessage("analysis.LocalIP"), localeMessage.getMessage("analysis.PeerDeviceName"), localeMessage.getMessage("analysis.PeerIP"));

        //wifi任务信息
        wifiInfoTableHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.mechanism"), localeMessage.getMessage("analysis.CRN"), "SSID");

        //拨测中断top10
        dialBrokenTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.TargetIP"), localeMessage.getMessage("alarmDegradationPath.targetName"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.CID"));

        //拨测丢包劣化top10
        dialPackTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.TargetIP"), localeMessage.getMessage("alarmDegradationPath.targetName"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.PLDT"), localeMessage.getMessage("analysis.CDOPLAD"));

        //拨测时延劣化top10
        dialDelayTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.TargetIP"), localeMessage.getMessage("alarmDegradationPath.targetName"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.DDT"), localeMessage.getMessage("analysis.CDODD"));

        //拨测复合质差
        dialCompoundTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("alarmDegradationPath.TargetIP"), localeMessage.getMessage("alarmDegradationPath.targetName"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.Deterioration"));

        //链路质差top10
        linkCompoundTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.link"), localeMessage.getMessage("analysis.NOTA"), localeMessage.getMessage("analysis.NOAF"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.Deterioration"), localeMessage.getMessage("analysis.ISD"), localeMessage.getMessage("analysis.DST"));

        //中继中断top10
        repeatBrokenTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.TrunkName"), localeMessage.getMessage("analysis.LocalAddress"), localeMessage.getMessage("analysis.PeerAddress"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.CID"));

        //中继丢包劣化top10
        repeatPackTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.TrunkName"), localeMessage.getMessage("analysis.LocalAddress"), localeMessage.getMessage("analysis.PeerAddress"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.PLDT"), localeMessage.getMessage("analysis.CDOPLAD"));

        //中继时延劣化top10
        repeatDelayTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.TrunkName"), localeMessage.getMessage("analysis.LocalAddress"), localeMessage.getMessage("analysis.PeerAddress"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.DDT"), localeMessage.getMessage("analysis.CDODD"));

        //中继复合质差top10
        repeatCompoundTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.TrunkName"), localeMessage.getMessage("analysis.LocalAddress"), localeMessage.getMessage("analysis.PeerAddress"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.Deterioration"));

        //专线中断top10
        specialBrokenTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.AII"), localeMessage.getMessage("analysis.ZsideInternet"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.CID"));

        //专线丢包top10
        specialPackTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.AII"), localeMessage.getMessage("analysis.ZsideInternet"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.PLDT"), localeMessage.getMessage("analysis.APLT"));

        //专线时延top10
        specialDelayTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.AII"), localeMessage.getMessage("analysis.ZsideInternet"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.DDT"), localeMessage.getMessage("analysis.CDODD"));

        //专线复合质差top10
        specialCompoundTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.AII"), localeMessage.getMessage("analysis.ZsideInternet"), localeMessage.getMessage("analysis.availability"), localeMessage.getMessage("analysis.ExcellentRate"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.Deterioration"));

        //专线流量top10
        specialFlowTopHead = Arrays.asList(localeMessage.getMessage("analysis.time"), localeMessage.getMessage("analysis.PrivateLineName"), localeMessage.getMessage("analysis.lineBandwidth"), localeMessage.getMessage("analysis.Operator"), localeMessage.getMessage("analysis.congestionDuration"), localeMessage.getMessage("analysis.CorrelationFailure"));

        //wifi质差TOP10
        wifiAnalysisTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.DetectionTime"), localeMessage.getMessage("analysis.CN"), "SSID", localeMessage.getMessage("analysis.questionItem"), localeMessage.getMessage("analysis.OverallRating"), localeMessage.getMessage("analysis.Overview"));

        //wifi问题项分析
        wifiProblemTopHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.questionItem"), localeMessage.getMessage("analysis.illustrate"), localeMessage.getMessage("analysis.OS"), localeMessage.getMessage("analysis.DOQD"));

        //分组统计列表
        groupInfoHead = Arrays.asList(localeMessage.getMessage("analysis.serialNumber"), localeMessage.getMessage("analysis.Group"), localeMessage.getMessage("analysis.total"), localeMessage.getMessage("analysis.NN"), localeMessage.getMessage("analysis.NOI"), localeMessage.getMessage("analysis.DN"));

    }

    @Override
    public void updateErrorStatus(Integer recordIdDoc, Integer recordIdPPT, String message) {
        if (recordIdDoc != null) {
            generateReportMapper.updateReportStatus(0, recordIdDoc, message);
        }
        if (recordIdPPT != null) {
            generateReportMapper.updateReportStatus(0, recordIdPPT, message);
        }
    }

    @Override
    public String generateReport(GenerateReportQuery query, List<Integer> orgIds, Integer recordIdDoc, Integer recordIdPPT) {
        if (recordIdDoc == null && recordIdPPT == null) {
            return "";
        }
        Integer recordId = recordIdDoc == null ? recordIdPPT : recordIdDoc;
        try {
            long startTimeLong = System.currentTimeMillis() / 1000;
            init();
            templateDocPath = templatePath + getFileName(templatePath, "docx");//模板文件路径
            templatePPTPath = templatePath + getFileName(templatePath, "pptx");//模板文件路径

            templateHtmlPath = templatePath + "html" + File.separator;

            templateBMapPath = templateHtmlPath + "bmap";

            templateSpecialPath = templateHtmlPath + "special";

            templateAlarmListPath = templateHtmlPath + "alarmList";

            templateAlarmFlowListPath = templateHtmlPath + "alarmFlowList";

            targetPathStr = targetPath + "record_" + recordId;
            //创建文件夹
            FileUtils.createDir(targetPathStr);
            XMLSlideShow ppt = new XMLSlideShow(new FileInputStream(templatePPTPath));
            //创建图片文件夹
            FileUtils.createDir(targetPathStr + File.separator + "image");
            //复制js基础文件
            FileUtils.copyFile(templateHtmlPath, targetPathStr);
            //复制
            //获取模板对象
            InputStream is = new FileInputStream(templateDocPath);
            XWPFDocument doc = new XWPFDocument(is);
            //处理接下来模块的数据查询时间
            calcQueryTime(query);
            //获取时间内的所有事件的时长
            List<AlarmData> alarmDataList = generateReportMapper.getAlarmDataList(query);
//            long totalTime = alarmDataList.stream().mapToLong(it -> it.getAlarmRecoveryTime() - it.getAlarmStartTime()).sum();
//            Integer time = Math.toIntExact(180 + (totalTime / 100000));
//            updateTime(time,recordIdDoc,recordIdPPT);
            /*
             整体概述
             */
            //开始时间
            String startTime = sdf.format(new Date(query.getStartTime() * 1000));
            //结束时间
            String endTime = sdf.format(new Date(query.getEndTime() * 1000));
            //当前月份
            Calendar calendar = Calendar.getInstance();
            int month = calendar.get(Calendar.MONTH) + 1;
            String generateDate = calendar.get(Calendar.YEAR) + "/" + month;
            //天数
            Integer dayCount = Math.toIntExact((query.getEndTime() - query.getStartTime()) / (60 * 60 * 24)) + 1;
            //获取组织机构名称
            String orgName = generateReportMapper.getOrgName(query.getOrgId());
            Set<Integer> repeatIdSet = new HashSet<>();
            Set<Integer> taskIdSet = new HashSet<>();

            //获取拨测任务id
            List<Integer> taskIdList = generateReportMapper.getTaskIdList(orgIds, query.getGroupIds());
            if (taskIdList.size() == 0) {
                taskIdList.add(-1);
            }
            //获取中继任务id
            List<Integer> repeatIdList = generateReportMapper.getRepeatIdList(orgIds);
            if (repeatIdList.size() == 0) {
                repeatIdList.add(-1);
            }
            //获取专线任务id
            List<Integer> specialIdList = generateReportMapper.getSpecialIdList(orgIds);
            if (specialIdList.size() == 0) {
                specialIdList.add(-1);
            }
            //拨测分析分组统计信息
            List<GroupInfoData> dialGroupInfoDataList = getGroupInfoData(DataTypeEnum.DIAL, query, taskIdList, taskIdSet);
            //中继分组统计信息
            List<GroupInfoData> repeatGroupInfoDataList = getGroupInfoData(DataTypeEnum.REPEAT, query, repeatIdList, repeatIdSet);
            //获取拨测任务数量
            Integer dialTaskCount = query.getGroupIds() == null || query.getGroupIds().size() == 0 ? generateReportMapper.getTaskCount(orgIds, query.getGroupIds()) : taskIdSet.size();
            //获取中继数量
            Integer repeatTaskCount = query.getGroupIds() == null || query.getGroupIds().size() == 0 ? generateReportMapper.getRepeatCount(orgIds) : repeatIdSet.size();
            //获取专线数量
            Integer specialTaskCount = generateReportMapper.getSpecialCount(orgIds);
            taskIdList = query.getGroupIds() == null || query.getGroupIds().size() == 0 ? taskIdList : new ArrayList<>(taskIdSet);
            //获取中继任务id
            repeatIdList = query.getGroupIds() == null || query.getGroupIds().size() == 0 ? repeatIdList : new ArrayList<>(repeatIdSet);
            //wifi测试次数
            Integer wifiCount = 0;
            //获取拨测任务信息
            List<DialTaskInfoData> taskInfoDataList = generateReportMapper.getDialTaskInfo(orgIds, query.getGroupIds());
            if (!CollectionUtils.isEmpty(taskInfoDataList)) {
                Map<String, String> map = new HashMap<>(10);
                List<DataTable> netDeviceTypeList = dataTableQueryService.findDataListByKey("netDeviceType");
                if (!CollectionUtils.isEmpty(netDeviceTypeList)) {
                    netDeviceTypeList.forEach(dataTable -> {
                        map.put(dataTable.getValue(), dataTable.getLable());
                    });
                }
                String unknown = map.get("7");
                taskInfoDataList.forEach(dialTaskInfoData -> {
                    String destType = dialTaskInfoData.getDestType();
                    if (StringUtils.isNotBlank(destType)) {
                        dialTaskInfoData.setDestType(map.getOrDefault(destType, unknown));
                    }
                });
            }
            //获取专线信息
            List<SpecialTaskInfoData> specialTaskInfoDataList = generateReportMapper.getSpecialTaskInfo(orgIds);
            getOperator(specialTaskInfoDataList);
            //中继任务信息
            List<RepeatTaskInfoData> repeatTaskInfoDataList = generateReportMapper.getRepeatTaskInfo(orgIds);
            repeatTaskInfoDataList.sort(Comparator.comparing(RepeatTaskInfoData::getOrder));
            //获取wifi分析信息
            List<WifiInfoData> wifiInfoDataList = getWifiInfo(orgIds, query);
            /*
            拨测相关模块
             */
            //拨测分析整体统计信息
            OverViewData dialOverview = getOverview(DataTypeEnum.DIAL, query, dialTaskCount, taskIdList);
            //总体信息概述拨测
            String dialAnalysisPath = getAnalysisInfoHtml(DataTypeEnum.DIAL, targetPathStr, dialOverview);
            //替换word
//            WordUtils.imageToWord(doc,dialAnalysisPath,"analysisInfoHtml",overviewImageRatio);
            //2.问题分析-全量数据
            List<ShowTopData> dialTopData = findTaskAnalysisTop(query, 0, taskIdList);
            //获取拨测中断top10
            List<Integer> dialBrokenTopIdList = new ArrayList<>(), dialPackTopIdList = new ArrayList<>(), dialDelayTopIdList = new ArrayList<>();
            List<DialTaskTopData> dialBrokenTopList = filterDialData(dialTopData, 0, dialBrokenTopIdList);
            //获取拨测丢包劣化top10
            List<DialTaskTopData> dialPackLossTopList = filterDialData(dialTopData, 1, dialPackTopIdList);
            //获取拨测时延劣化top10
            List<DialTaskTopData> dialDelayTopList = filterDialData(dialTopData, 2, dialDelayTopIdList);
            //获取拨测复合质差top10
            List<DialTaskCompoundTopData> dialCompoundTop = filterDialCompoundData(dialTopData);
            List<DialLinkCompoundTopData> linkCompoundTop = findLinkCompoundTopData(query, taskIdList);
            /*
            中继相关模块
             */
            //1.概述
            OverViewData repeatOverview = getOverview(DataTypeEnum.REPEAT, query, repeatTaskCount, repeatIdList);
            String repeatAnalysisPath = getAnalysisInfoHtml(DataTypeEnum.REPEAT, targetPathStr, repeatOverview);
            //替换word

            List<Integer> repeatBrokenTopIdList = new ArrayList<>(), repeatPackTopIdList = new ArrayList<>(), repeatDelayTopIdList = new ArrayList<>();
            //2.问题分析-中继全量数据
            List<ShowTopData> repeatTopData = findTaskAnalysisTop(query, 1, repeatIdList);
            //获取中继中断top10
            List<RepeatTopData> repeatBrokenTopList = filterRepeatData(repeatTopData, 0, repeatBrokenTopIdList);
            //获取中继丢包劣化top10
            List<RepeatTopData> repeatPackLossTopList = filterRepeatData(repeatTopData, 1, repeatPackTopIdList);
            //获取中继时延劣化top10
            List<RepeatTopData> repeatDelayTopList = filterRepeatData(repeatTopData, 2, repeatDelayTopIdList);
            //获取中继复合质差top10
            List<RepeatTaskCompoundTopData> repeatCompoundTop = filterRepeatCompoundData(repeatTopData);

            /*
              专线相关模块
             */
            //1.概述
            OverViewData specialOverview = getOverview(DataTypeEnum.SPECIAL, query, specialTaskCount, specialIdList);
            String specialAnalysisPath = getAnalysisInfoHtml(DataTypeEnum.SPECIAL, targetPathStr, specialOverview);
            Map<String, String> imagePathMap = new HashMap<>();
            imagePathMap.put("repeatInfoHtml", repeatAnalysisPath);
            imagePathMap.put("analysisInfoHtml", dialAnalysisPath);
            imagePathMap.put("specialAnalysisInfoHtml", specialAnalysisPath);
            WordUtils.imageToWord(doc, imagePathMap, distConfig, true);
            PPTUtils.imageToPPT(ppt, pptDistConfig, imagePathMap);
            //替换word
//            WordUtils.imageToWord(doc,specialAnalysisPath,"specialAnalysisInfoHtml",overviewImageRatio);
//            Thread.sleep(1000);
            //拨测分析分组统计信息
//			List<GroupInfoData> specialGroupInfoDataList = getGroupInfoData(DataTypeEnum.SPECIAL, query, specialIdList);
            //2.问题分析-专线全量数据(专线与中继表头格式一样，可以共用)
            List<ShowTopData> specialTopData = findTaskAnalysisTop(query, 5, specialIdList);
            List<Integer> specialBrokenTopIdList = new ArrayList<>(), specialPackTopIdList = new ArrayList<>(), specialDelayTopIdList = new ArrayList<>();
            //获取专线中断top10
            List<RepeatTopData> specialBrokenTopList = filterRepeatData(specialTopData, 0, specialBrokenTopIdList);
            //获取专线丢包劣化top10
            List<RepeatTopData> specialPackLossTopList = filterRepeatData(specialTopData, 1, specialPackTopIdList);
            //获取专线时延劣化top10
            List<RepeatTopData> specialDelayTopList = filterRepeatData(specialTopData, 2, specialDelayTopIdList);
            //获取专线复合质差top10
            List<RepeatTaskCompoundTopData> specialCompoundTop = filterRepeatCompoundData(specialTopData);
            //获取专线流量top10
            List<SpecialFlowTopData> specialFlowTopDataList = getSpecialFlowTop(specialTaskInfoDataList, orgIds, query);
            if (specialFlowTopDataList.size() > 10) {
                specialFlowTopDataList = specialFlowTopDataList.subList(0, 10);
            }
//            List<SpecialFlowTopData> specialFlowTopDataList = new ArrayList<>();

            /*
            WIFI
             */
            //1.总体概述
            WifiOverViewData wifiOverview = getWifiOverview(DataTypeEnum.WIFI, query, orgIds);

            //2.质差top10
            List<WifiTopData> wifiTopDataList = getWifiTopData(orgIds, query);
            //3.总结问题项
            List<WifiProblemData> problemDataList = getWifiProblemData(orgIds, query);
            problemDataList.sort(Comparator.comparing(WifiProblemData::getQualityCount).reversed());
            for (int i = 0; i < problemDataList.size(); i++) {
                problemDataList.get(i).setOrder(i + 1);
            }

            /*
            典型故障分析
             */
            //时延故障
            Map<Integer, List<Integer>> idMap = new HashMap<>();
            idMap.put(DataTypeEnum.DIAL.getValue(), taskIdList);
            idMap.put(DataTypeEnum.REPEAT.getValue(), repeatIdList);
            idMap.put(DataTypeEnum.SPECIAL.getValue(), specialIdList);
            //时延
            List<CaseData> delayCaseDataList = getCaseData(query, dialDelayTopIdList, repeatDelayTopIdList, specialDelayTopIdList, AlarmTypeEnum.DELAY, idMap, alarmDataList.stream().filter(it -> it.getAlarmType().equals(AlarmTypeEnum.DELAY.getValue())).collect(Collectors.toList()));
//            //丢包
            List<CaseData> packCaseDataList = getCaseData(query, dialDelayTopIdList, repeatDelayTopIdList, specialDelayTopIdList, AlarmTypeEnum.PACKET_LOSS, idMap, alarmDataList.stream().filter(it -> it.getAlarmType().equals(AlarmTypeEnum.PACKET_LOSS.getValue())).collect(Collectors.toList()));
//            //中断
            List<CaseData> brokenCaseDataList = getCaseData(query, dialBrokenTopIdList, repeatBrokenTopIdList, specialBrokenTopIdList, AlarmTypeEnum.BREAK, idMap, alarmDataList.stream().filter(it -> it.getAlarmType().equals(AlarmTypeEnum.BREAK.getValue())).collect(Collectors.toList()));
//            if(delayCaseDataList.size() > 2){
//                delayCaseDataList = delayCaseDataList.subList(0,2);
//            }
//            if(packCaseDataList.size() > 2){
//                packCaseDataList = packCaseDataList.subList(0,2);
//            }
//            if(brokenCaseDataList.size() > 2){
//                brokenCaseDataList = brokenCaseDataList.subList(0,2);
//            }
            /*
             * 写入word/pptz
             */
            //写入文本替换的内容
            Map<String, Object> replaceMap = new HashMap<>();
            replaceMap.put("orgName", orgName);
            replaceMap.put("providerName", query.getProviderName());
            replaceMap.put("dialTaskCount", dialTaskCount + "");
            replaceMap.put("repeatTaskCount", repeatTaskCount + "");
            replaceMap.put("specialTaskCount", specialTaskCount + "");
            replaceMap.put("wifiCount", wifiOverview.getTotalCount() + "");
            replaceMap.put("generateDate", generateDate);
            replaceMap.put("startTime", startTime);
            replaceMap.put("endTime", endTime);
            replaceMap.put("dayCount", dayCount + "");
            replaceMap.put("dialBrokenCount", dialOverview.getBrokenCount() + "");
            replaceMap.put("dialBrokenRate", dialOverview.getBrokenCountRate() + "%");
            replaceMap.put("dialDegCount", dialOverview.getDegCount() + "");
            replaceMap.put("dialDegRate", dialOverview.getDegCountRate() + "%");
            replaceMap.put("dialNormalCount", dialOverview.getNormalCount() + "");
            replaceMap.put("dialNormalRate", dialOverview.getNormalCountRate() + "%");

            replaceMap.put("repeatBrokenCount", repeatOverview.getBrokenCount() + "");
            replaceMap.put("repeatBrokenRate", repeatOverview.getBrokenCountRate() + "%");
            replaceMap.put("repeatDegCount", repeatOverview.getDegCount() + "");
            replaceMap.put("repeatDegRate", repeatOverview.getDegCountRate() + "%");
            replaceMap.put("repeatNormalCount", repeatOverview.getNormalCount() + "");
            replaceMap.put("repeatNormalRate", repeatOverview.getNormalCountRate() + "%");
            replaceMap.put("specialBrokenCount", specialOverview.getBrokenCount() + "");
            replaceMap.put("specialBrokenRate", specialOverview.getBrokenCountRate() + "%");
            replaceMap.put("specialDegCount", specialOverview.getDegCount() + "");
            replaceMap.put("specialDegRate", specialOverview.getDegCountRate() + "%");
            replaceMap.put("specialNormalCount", specialOverview.getNormalCount() + "");
            replaceMap.put("specialNormalRate", specialOverview.getNormalCountRate() + "%");

            replaceMap.put("wifiTotalCount", wifiOverview.getTotalCount());
            replaceMap.put("wifiLossCount", wifiOverview.getLossCount());
            replaceMap.put("wifiLossRate", wifiOverview.getLossRate());
            replaceMap.put("wifiMiddleCount", wifiOverview.getMiddleCount());
            replaceMap.put("wifiMiddleRate", wifiOverview.getMiddleRate());
            replaceMap.put("wifiGoodCount", wifiOverview.getGoodCount());
            replaceMap.put("wifiGoodRate", wifiOverview.getGoodRate());
            replaceMap.put("wifiFineCount", wifiOverview.getFineCount());
            replaceMap.put("wifiFineRate", wifiOverview.getFineRate());

            replaceMap.put("dialTips", taskInfoDataList.size() >= 50 ? dialTips : "");
            replaceMap.put("repeatTips", repeatTaskInfoDataList.size() >= 50 ? repeatTips : "");
            replaceMap.put("specialTips", specialTaskInfoDataList.size() >= 50 ? specialTips : "");
            replaceMap.put("dialGroupTips", dialGroupInfoDataList.size() >= 10 ? dialGroupTips : "");
            replaceMap.put("repeatGroupTips", repeatGroupInfoDataList.size() >= 10 ? dialGroupTips : "");
            replaceMap.put("wifiTips", wifiInfoDataList.size() >= 50 ? wifiTips : "");
//            replaceMap.put("specialBrokenCount",wifiov.getBrokenCount()+"");
//            replaceMap.put("specialBrokenRate",specialOverview.getBrokenCountRate()+"%");
//            replaceMap.put("specialDegCount",specialOverview.getDegCount()+"");
//            replaceMap.put("specialDegRate",specialOverview.getDegCountRate()+"%");
//            replaceMap.put("specialNormalCount",specialOverview.getNormalCount()+"");
//            replaceMap.put("specialNormalRate",specialOverview.getNormalCountRate()+"%");
//            replaceMap.put("dialSummary",dialSummary);
//            replaceMap.put("repeatSummary",repeatSummary);
//            replaceMap.put("specialSummary",specialSummary);
            WordUtils.replaceTextToWord(doc, replaceMap);//替换至word中
            PPTUtils.replaceText(ppt, replaceMap);
            //写入表格替换内容
            List<TableData> tableDataList = new ArrayList<>();
            TableData dialTaskTable = new TableData();
            dialTaskTable.setKey("dialTaskInfoTable");
            dialTaskTable.setDataList(taskInfoDataList);
            dialTaskTable.setHeadList(dialTaskInfoTableHead);
            tableDataList.add(dialTaskTable);

            TableData linkCompoundTable = new TableData();
            linkCompoundTable.setKey("linkCompoundTop10");
            linkCompoundTable.setDataList(linkCompoundTop);
            linkCompoundTable.setHeadList(linkCompoundTopHead);
            tableDataList.add(linkCompoundTable);

            TableData dialGroupInfoTable = new TableData();
            dialGroupInfoTable.setKey("dialGroupInfoTable");
            dialGroupInfoTable.setDataList(dialGroupInfoDataList);
            dialGroupInfoTable.setHeadList(groupInfoHead);
            tableDataList.add(dialGroupInfoTable);

            TableData repeatGroupInfoTable = new TableData();
            repeatGroupInfoTable.setKey("repeatGroupInfoTable");
            repeatGroupInfoTable.setDataList(repeatGroupInfoDataList);
            repeatGroupInfoTable.setHeadList(groupInfoHead);
            tableDataList.add(repeatGroupInfoTable);

            TableData specialTaskTable = new TableData();
            specialTaskTable.setKey("specialTaskInfoTable");
            specialTaskTable.setDataList(specialTaskInfoDataList);
            specialTaskTable.setHeadList(specialTaskInfoTableHead);
            tableDataList.add(specialTaskTable);

            TableData repeatTaskTable = new TableData();
            repeatTaskTable.setKey("repeatTaskInfoTable");
            repeatTaskTable.setDataList(repeatTaskInfoDataList);
            repeatTaskTable.setHeadList(repeatTaskInfoTableHead);
            tableDataList.add(repeatTaskTable);

            TableData wifiInfoTable = new TableData();
            wifiInfoTable.setKey("wifiInfoTable");
            wifiInfoTable.setDataList(wifiInfoDataList);
            wifiInfoTable.setHeadList(wifiInfoTableHead);
            tableDataList.add(wifiInfoTable);

            TableData dialBrokenTopTable = new TableData();
            dialBrokenTopTable.setKey("dialBrokenTop10");
            dialBrokenTopTable.setDataList(dialBrokenTopList);
            dialBrokenTopTable.setHeadList(dialBrokenTopHead);
            tableDataList.add(dialBrokenTopTable);

            TableData dialPackLossTopTable = new TableData();
            dialPackLossTopTable.setKey("dialPackLossTop10");
            dialPackLossTopTable.setDataList(dialPackLossTopList);
            dialPackLossTopTable.setHeadList(dialPackTopHead);
            tableDataList.add(dialPackLossTopTable);

            TableData dialDelayTopTable = new TableData();
            dialDelayTopTable.setKey("dialDelayTop10");
            dialDelayTopTable.setDataList(dialDelayTopList);
            dialDelayTopTable.setHeadList(dialDelayTopHead);
            tableDataList.add(dialDelayTopTable);

            TableData dialCompoundTopTable = new TableData();
            dialCompoundTopTable.setKey("dialCompoundTop10");
            dialCompoundTopTable.setDataList(dialCompoundTop);
            dialCompoundTopTable.setHeadList(dialCompoundTopHead);
            tableDataList.add(dialCompoundTopTable);

//            WordTableData linkCompoundTopTable = new WordTableData();
//            linkCompoundTopTable.setKey("linkCompoundTop10");
//            linkCompoundTopTable.setDataList(linkCompoundTop);
//            linkCompoundTopTable.setHeadList(linkCompoundTopHead);
//            tableDataList.add(linkCompoundTopTable);

            TableData repeatBrokenTopTable = new TableData();
            repeatBrokenTopTable.setKey("repeatBrokenTop10");
            repeatBrokenTopTable.setDataList(repeatBrokenTopList);
            repeatBrokenTopTable.setHeadList(repeatBrokenTopHead);
            tableDataList.add(repeatBrokenTopTable);

            TableData repeatPackLossTopTable = new TableData();
            repeatPackLossTopTable.setKey("repeatPackLossTop10");
            repeatPackLossTopTable.setDataList(repeatPackLossTopList);
            repeatPackLossTopTable.setHeadList(repeatPackTopHead);
            tableDataList.add(repeatPackLossTopTable);

            TableData repeatDelayTopTable = new TableData();
            repeatDelayTopTable.setKey("repeatDelayTop10");
            repeatDelayTopTable.setDataList(repeatDelayTopList);
            repeatDelayTopTable.setHeadList(repeatDelayTopHead);
            tableDataList.add(repeatDelayTopTable);

            TableData repeatCompoundTopTable = new TableData();
            repeatCompoundTopTable.setKey("repeatCompoundTop10");
            repeatCompoundTopTable.setDataList(repeatCompoundTop);
            repeatCompoundTopTable.setHeadList(repeatCompoundTopHead);
            tableDataList.add(repeatCompoundTopTable);

            TableData specialBrokenTopTable = new TableData();
            specialBrokenTopTable.setKey("specialBrokenTop10");
            specialBrokenTopTable.setDataList(specialBrokenTopList);
            specialBrokenTopTable.setHeadList(specialBrokenTopHead);
            tableDataList.add(specialBrokenTopTable);
            TableData specialPackLossTopTable = new TableData();
            specialPackLossTopTable.setKey("specialPackLossTop10");
            specialPackLossTopTable.setDataList(specialPackLossTopList);
            specialPackLossTopTable.setHeadList(specialPackTopHead);
            tableDataList.add(specialPackLossTopTable);

            TableData specialDelayTopTable = new TableData();
            specialDelayTopTable.setKey("specialDelayTop10");
            specialDelayTopTable.setDataList(specialDelayTopList);
            specialDelayTopTable.setHeadList(specialDelayTopHead);
            tableDataList.add(specialDelayTopTable);

            TableData specialCompoundTopTable = new TableData();
            specialCompoundTopTable.setKey("specialCompoundTop10");
            specialCompoundTopTable.setDataList(specialCompoundTop);
            specialCompoundTopTable.setHeadList(specialCompoundTopHead);
            tableDataList.add(specialCompoundTopTable);

            TableData specialFlowTopTable = new TableData();
            specialFlowTopTable.setKey("specialFlowTop10");
            specialFlowTopTable.setDataList(specialFlowTopDataList);
            specialFlowTopTable.setHeadList(specialFlowTopHead);
            tableDataList.add(specialFlowTopTable);

            TableData wifiTopTable = new TableData();
            wifiTopTable.setKey("wifiTopTable");
            wifiTopTable.setDataList(wifiTopDataList);
            wifiTopTable.setHeadList(wifiAnalysisTopHead);
            tableDataList.add(wifiTopTable);

            TableData wifiProblemTable = new TableData();
            wifiProblemTable.setKey("wifiProblem");
            wifiProblemTable.setDataList(problemDataList);
            wifiProblemTable.setHeadList(wifiProblemTopHead);
            tableDataList.add(wifiProblemTable);

            WordUtils.exportBg(tableDataList, doc);
            //写入ppt
            PPTUtils.addTable(tableDataList, ppt);
            //在后面添加case的内容
            WordUtils.addCaseData(doc, delayCaseDataList, "delayCaseData", "delay", alarmConfig, alarmFlowConfig);
            PPTUtils.addCaseData(ppt, delayCaseDataList, "delayCaseData", "delay", pptAlarmConfig, pptAlarmFlowConfig);
            WordUtils.addCaseData(doc, packCaseDataList, "packCaseData", "pack", alarmConfig, alarmFlowConfig);
            PPTUtils.addCaseData(ppt, packCaseDataList, "packCaseData", "break", pptAlarmConfig, pptAlarmFlowConfig);
            WordUtils.addCaseData(doc, brokenCaseDataList, "brokenCaseData", "delay", alarmConfig, alarmFlowConfig);
            PPTUtils.addCaseData(ppt, brokenCaseDataList, "brokenCaseData", "delay", pptAlarmConfig, pptAlarmFlowConfig);
            FileOutputStream os;
            if (recordIdDoc != null) {
                os = new FileOutputStream(targetPathStr + File.separator + query.getReportName() + ".docx");
                doc.write(os);
                os.flush();
                os.close();
                //修改路径
                generateReportMapper.updateReportPath(recordIdDoc, targetPathStr + File.separator + query.getReportName() + ".docx");
                generateReportMapper.updateReportStatus(2, recordIdDoc, "");

            }
            if (recordIdPPT != null) {
                os = new FileOutputStream(targetPathStr + File.separator + query.getReportName() + ".pptx");
                ppt.write(os);
                os.flush();
                os.close();
                generateReportMapper.updateReportPath(recordIdPPT, targetPathStr + File.separator + query.getReportName() + ".pptx");
                generateReportMapper.updateReportStatus(2, recordIdPPT, "");
            }
//			//删除文件
//			deleteFiles(new File(targetPathStr));
        } catch (Exception e) {
            e.printStackTrace();
            return e.getMessage();
        }
        return "";
    }

    @Override
    public void updateTime(GenerateReportQuery query, List<Integer> orgIds, Integer recordIdDoc, Integer recordIdPPT) {
        List<AlarmData> alarmDataList = generateReportMapper.getAlarmDataList(query);
        long totalTime = alarmDataList.stream().mapToLong(it -> it.getAlarmRecoveryTime() - it.getAlarmStartTime()).sum();
        if (totalTime <= 0) {
            updateTime(300, recordIdDoc, recordIdPPT);
        } else {
            Integer time = Math.toIntExact(300 + ((totalTime / 80000) * 10));
            updateTime(time, recordIdDoc, recordIdPPT);
        }
    }

    @Transactional
    public void updateTime(Integer time, Integer recordIdDoc, Integer recordIdPPT) {
        time = Math.min(time, 60 * 60 * 2);
        if (recordIdDoc != null) {
            generateReportMapper.updateTime(time, recordIdDoc);
        }
        if (recordIdPPT != null) {
            generateReportMapper.updateTime(time, recordIdPPT);
        }
    }

    @Override
    public void deleteFiles(Integer recordIdDoc, Integer recordIdPPT) {
        Integer recordId = recordIdDoc == null ? recordIdPPT : recordIdDoc;
        targetPathStr = targetPath + "record_" + recordId;
        deleteFiles(new File(targetPathStr));
    }

    private void deleteFiles(File deleteFile) {
        try {
            if (deleteFile == null) {
                return;
            }
            for (File file : deleteFile.listFiles()) {
                if (file.getName().contains("docx") || file.getName().contains("pptx")) {
                    continue;
                }
                if (file.isDirectory()) {
                    deleteFiles(file);
                }
                if (!file.delete()) {
                    file.delete();
                }
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    private List<DialLinkCompoundTopData> findLinkCompoundTopData(GenerateReportQuery query, List<Integer> taskIdList) {
        List<DialLinkCompoundTopData> resultList = new ArrayList<>();
        if (taskIdList.size() == 0) {
            return resultList;
        }
        List<Integer> routeIdList = generateReportMapper.getRouteIdList(taskIdList);
        if (routeIdList.size() == 0) {
            return resultList;
        }
        List<Integer> linkIdList = generateReportMapper.getLinkIdList(routeIdList);
        if (linkIdList.size() == 0) {
            return resultList;
        }
        List<LinkTopData> topDataList = new ArrayList<>();
        if (query.isQueryNew()) {
            topDataList = generateReportClickMapper.getLinkDataList(query, linkIdList);
        }
        for (LinkTopData topData : topDataList) {
            String eventIdStr = topData.getEventIds().replace("[", "").replace("]", "");
            String[] eventIds = eventIdStr.split(",");
            topData.setEventIdList(handleIds(eventIds));
        }
        if (query.isQueryOld()) {//组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = getRunTimeData(query, DataTypeEnum.LINK.getValue(), linkIdList);
            List<LinkTopData> newList = new ArrayList<>(topDataList);
            Map<Integer, List<LinkTopData>> infoMap = newList.stream().collect(Collectors.groupingBy(LinkTopData::getDataId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer linkIds = runTimeData.getDataId();
                if (!infoMap.containsKey(linkIds)) {
                    LinkTopData newInfo = new LinkTopData();
                    newInfo.setDataId(linkIds);
                    newInfo.setBrokenDuration(0);
                    newInfo.setDegradationDuration(0);
                    newInfo.setEventIdList(new ArrayList<>());
                    infoMap.put(linkIds, Collections.singletonList(newInfo));
                    topDataList.add(newInfo);
                }
                LinkTopData info = infoMap.get(linkIds).get(0);
                info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getBrokenDuration().intValue());
                info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getDegradationDuration().intValue());
                //处理id
                String[] eventIds = runTimeData.getEventIds().split(",");
                info.getEventIdList().addAll(handleIds(eventIds));
            }
        }
        List<LinkTopData> resList = handleLinkData(topDataList, query.getStartTime(), query.getEndTime());
        resList.sort(Comparator.comparing(LinkTopData::getAllDuration).reversed());
        for (int i = 0; i < 10 && i < resList.size(); i++) {
            LinkTopData topData = resList.get(i);
            DialLinkCompoundTopData data = new DialLinkCompoundTopData();
            data.setOrder(i + 1);
            data.setIp(generateReportMapper.selectLinkIp(topData.getDataId()));
            data.setDestNum(topData.getDestIpNum());
            data.setAlarmNum(topData.getAffectEventNum());
            data.setBrokenCount(topData.getEventNum());
            data.setDegCount(topData.getDegradationEventNum());
            data.setBrokenTime(topData.getBrokenAllDuration() == null || topData.getBrokenAllDuration() == 0 ? "--" : calcTimeStr(topData.getBrokenAllDuration()));
            data.setDegTime(topData.getDegradationAllDuration() == null || topData.getDegradationAllDuration() == 0 ? "--" : calcTimeStr(topData.getDegradationAllDuration()));
            resultList.add(data);
        }
        return resultList;
    }

    private List<RunTimeDataPo> getRunTimeData(GenerateReportQuery query, int value, List<Integer> dataIdList) {
        List<RunTimeDataPo> resultList = new ArrayList<>();
        int size = dataIdList.size();
        int batchSize = 10000;

        for (int i = 0; i < size; i += batchSize) {
            int end = Math.min(i + batchSize, size);
            List<Integer> queryList = dataIdList.subList(i, end);
            resultList.addAll(generateReportMapper.getRunTimeDataList(query, value, queryList));
        }
        return resultList;
    }

    private Map<Integer, VNodeQualityEventInfo> handleAllEngineEventMap(List<List<Integer>> allIds, long startTime, long endTime) {
        /*List<String> allIds = new ArrayList<>();
        allIds = pages.stream().distinct().map(da->da.getEventIds()).collect(Collectors.toList());*/
        Map<Integer, VNodeQualityEventInfo> allEngineEventMap = new HashMap<>(12);
        if (null != allIds && allIds.size() > 0) {
//            List<Integer> eventAllIds = new ArrayList<>();
//            for (List<Integer> allId:allIds) {
////                List<String> eventIds = StringUtils.analysisManyArr(allId);
//                eventAllIds.addAll(allId);
//            }
            List<VNodeQualityEventInfo> allEngineEvent = new ArrayList<>();
            allEngineEvent = generateReportMapper.findAllAlarmEngineEventByIds(startTime, endTime);
            if (null != allEngineEvent && allEngineEvent.size() > 0) {
                for (VNodeQualityEventInfo vNodeQualityEventInfo : allEngineEvent) {
                    int durationOfTime = null != vNodeQualityEventInfo.getDurationOfTime() ? Integer.parseInt(String.valueOf(vNodeQualityEventInfo.getDurationOfTime())) : 0;
                    try {
                        vNodeQualityEventInfo.setLastActiveTs(null != vNodeQualityEventInfo.getStartTs() ? DateUtil.getAddOfSubDateHMS(vNodeQualityEventInfo.getStartTs(), 6, durationOfTime) : DateUtil.formatTime(new Date()));
                    } catch (Exception e) {
                        logger.error(e.getMessage());
                    }
                    allEngineEventMap.put(vNodeQualityEventInfo.getId(), vNodeQualityEventInfo);
                }
            }
        }
        return allEngineEventMap;
    }

    private List<LinkTopData> handleLinkData(List<LinkTopData> pages, long startTime, long endTime) {
        List<LinkTopData> resPages = new ArrayList<>();
        Map<String, EngineLinkVo> engineLinkVosMap = new HashMap<>(12);
        List<List<Integer>> allIds = pages.stream().distinct().map(LinkTopData::getEventIdList).collect(Collectors.toList());
        Map<Integer, VNodeQualityEventInfo> allEngineEventMap = handleAllEngineEventMap(allIds, startTime, endTime);
        // 去空格
        for (LinkTopData page : pages) {
            try {
                List<Integer> eventIds = page.getEventIdList();
                //获取该链路的所有事件数据
                List<VNodeQualityEventInfo> vNodeQualityEventInfos = new ArrayList<>();
                if (allEngineEventMap.size() > 0 && eventIds.size() > 0) {
                    for (Integer eventId : eventIds) {
                        VNodeQualityEventInfo vNodeQualityEventInfo = allEngineEventMap.get(eventId);
                        if (null != vNodeQualityEventInfo) {
                            vNodeQualityEventInfo.setStartTsStamp(DateUtil.dateToStampTwo(vNodeQualityEventInfo.getStartTs()));
                            vNodeQualityEventInfos.add(vNodeQualityEventInfo);
                        }
                    }
                }
                long destIpNumLong = vNodeQualityEventInfos.stream().map(VNodeQualityEventInfo::getDestIp).filter(com.wdkj.plugs.utils.string.StringUtils::isNotEmpty).distinct().count();
                int destIpNum = Integer.parseInt(String.valueOf(destIpNumLong));
                //中断事件
                List<VNodeQualityEventInfo> brokenEvens = vNodeQualityEventInfos.stream().filter(node -> 1 == node.getEventType()).collect(Collectors.toList());
                //劣化事件
                List<VNodeQualityEventInfo> degradationEvens = vNodeQualityEventInfos.stream().filter(node -> 2 == node.getEventType() || 3 == node.getEventType()).collect(Collectors.toList());
                //处理获取劣化次数
                //1中断和劣化统一时间发生，劣化事件id被覆盖后处理后，还有得所有劣化事件ids
                List<VNodeQualityEventInfo> vNodeQualityBrokenMixedEventInfos = handleBrokenStartAndEndTime(brokenEvens);
                page.setEventNum(null == vNodeQualityBrokenMixedEventInfos ? 0 : vNodeQualityBrokenMixedEventInfos.size());//中断次数
                int degradationCount = handleDegradationCount(vNodeQualityBrokenMixedEventInfos, degradationEvens);
                if (0 == page.getDegradationDuration()) {
                    page.setDegradationEventNum(0);//次数
                } else {
                    page.setDegradationEventNum(degradationCount);//次数
                }
                page.setAffectEventNum(vNodeQualityEventInfos.size());//该链路所有的关联事件数
                page.setEventIds(vNodeQualityEventInfos.stream().map(node -> String.valueOf(node.getId())).collect(Collectors.joining(", ")));//事件ids
                page.setDestIpNum(destIpNum);//影响目标数
                int brokenDuration = null != page.getBrokenDuration() ? page.getBrokenDuration() : 0;
                int degradationDuration = null != page.getDegradationDuration() ? page.getDegradationDuration() : 0;
                page.setBrokenAllDuration(brokenDuration * destIpNum);
                page.setDegradationAllDuration(degradationDuration * destIpNum);
                page.setQualityDuration((brokenDuration + degradationDuration));
                page.setQualityAllDuration((brokenDuration + degradationDuration) * destIpNum);
                Integer degradationNum = page.getDegradationEventNum();
                Integer brokenDurationNum = page.getEventNum();
                if (degradationNum == 0 && brokenDurationNum == 0) {
                    continue;
                }
                resPages.add(page);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return resPages;
    }

    public static Integer handleDegradationCount(List<VNodeQualityEventInfo> nodeQualityBrokenEventInfos, List<VNodeQualityEventInfo> nodeQualityDegradationEventInfos) throws ParseException {
        SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
        int degradationCount = 0;
        if (null == nodeQualityDegradationEventInfos || nodeQualityDegradationEventInfos.size() == 0) {
            return degradationCount;
        }
        List<VNodeQualityEventInfo> degradationEventInfos = handleBrokenStartAndEndTime(nodeQualityDegradationEventInfos);
        for (VNodeQualityEventInfo nodeQualityDegradationEventInfo : degradationEventInfos) {
            Date degradationStartTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getStartTs());
            Date degradationEndTime = simpleDateFormat.parse(nodeQualityDegradationEventInfo.getLastActiveTs());
            degradationCount = degradationCount + 1;
            if (null != nodeQualityBrokenEventInfos && nodeQualityBrokenEventInfos.size() > 0) {
                for (VNodeQualityEventInfo nodeQualityBrokenEventInfo : nodeQualityBrokenEventInfos) {
                    /*if(nodeQualityDegradationEventInfo.getLinkId().equals(nodeQualityBrokenEventInfo.getLinkId())){*/
                    Date brokenStartTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getStartTs());
                    Date brokenEndTime = simpleDateFormat.parse(nodeQualityBrokenEventInfo.getLastActiveTs());
                    if (degradationStartTime.getTime() < brokenStartTime.getTime() &&
                            degradationEndTime.getTime() > brokenEndTime.getTime()) {
                        degradationCount = degradationCount + 1;
                    }
                    /*}*/
                }
            }
        }
        return degradationCount;
    }

    public static List<VNodeQualityEventInfo> handleBrokenStartAndEndTime(List<VNodeQualityEventInfo> nodeQualityEventInfos) throws ParseException {
        if (null == nodeQualityEventInfos || nodeQualityEventInfos.size() == 0) {
            return null;
        }
        nodeQualityEventInfos = nodeQualityEventInfos.stream().sorted(Comparator.comparing(VNodeQualityEventInfo::getStartTsStamp)).collect(Collectors.toList());
        Map<Integer, List<VNodeQualityEventInfo>> groupMap = nodeQualityEventInfos.stream().collect(Collectors.groupingBy(p -> 0));
        List<VNodeQualityEventInfo> resNodeQualityEventInfos = new ArrayList<>();
        groupMap.forEach((linkId, list) -> {
            Map dateMap = new ConcurrentSkipListMap<>();
            SimpleDateFormat simpleDateFormat = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            for (VNodeQualityEventInfo vNodeQualityEventInfo : list) {
                Date startTime = null;
                Date endTime = null;
                try {
                    startTime = simpleDateFormat.parse(vNodeQualityEventInfo.getStartTs());
                    endTime = simpleDateFormat.parse(vNodeQualityEventInfo.getLastActiveTs());
                } catch (ParseException e) {
                    e.printStackTrace();
                }
                if (startTime.after(endTime)) continue;
                if (null == dateMap || dateMap.size() == 0) {
                    dateMap.put(startTime, endTime);
                    continue;
                }
                //TreeMap能自动根据Key排序，只需要合并交集
                //1、有交集则合并
                //2、没有交集则添加
                Iterator iterator = dateMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry entry = (Map.Entry) iterator.next();
                    Date start = (Date) entry.getKey();
                    Date end = (Date) entry.getValue();
                    if (startTime.before(start) && (endTime.after(start) ||
                            endTime.equals(start)) && (endTime.before(end) || endTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(startTime, end);
                    } else if (startTime.before(start) && endTime.after(end)) {
                        iterator.remove();
                        dateMap.put(startTime, endTime);
                    } else if (endTime.after(end) && (startTime.after(start) ||
                            startTime.equals(start)) && (startTime.before(end) || startTime.equals(end))) {
                        iterator.remove();
                        dateMap.put(start, endTime);
                    } else if (endTime.before(start) || startTime.after(end)) {
                        if (!iterator.hasNext())
                            dateMap.put(startTime, endTime);
                    }
                }
            }
            Iterator<Map.Entry<Date, Date>> entries = dateMap.entrySet().iterator();
            List<VNodeQualityEventInfo> mixedNodeQualityEventInfos = new ArrayList<>();
            while (entries.hasNext()) {
                Map.Entry<Date, Date> entry = entries.next();
                Date mapKey = entry.getKey();
                Date mapValue = entry.getValue();
                VNodeQualityEventInfo vNodeQualityEventInfo = new VNodeQualityEventInfo();
                vNodeQualityEventInfo.setStartTs(simpleDateFormat.format(mapKey));
                vNodeQualityEventInfo.setLastActiveTs(simpleDateFormat.format(mapValue));
                vNodeQualityEventInfo.setLinkId(linkId);
                mixedNodeQualityEventInfos.add(vNodeQualityEventInfo);
            }
            resNodeQualityEventInfos.addAll(mixedNodeQualityEventInfos);
        });

        return resNodeQualityEventInfos;
    }

    private List<Integer> handleIds(String[] eventIds) {
        List<Integer> newList = new ArrayList<>();
        for (String eventId : eventIds) {
            try {
                newList.add(Integer.parseInt(eventId));
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
        return newList;
    }

    private String getDeviceName(String gatherCode, String ip, List<Integer> orgIds, Integer routeId) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setIp(ip);
        query.setLinkId(routeId);
        NodeIpDeviceName nodeIpDeviceName = trendAnalysisRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }

    private String getFileName(String templatePath, String prefix) {
        File file = new File(templatePath);
        if (!file.isDirectory()) {
            return null;
        }
        for (File listFile : Objects.requireNonNull(file.listFiles())) {
            if (listFile.getName().contains(prefix)) {
                return listFile.getName();
            }
        }
        return null;
    }

    private String getAnalysisInfoHtml(DataTypeEnum type, String targetPathStr, OverViewData dialOverview) {
        Map<String, Object> replaceMap = new HashMap<>();
        replaceMap.put("${totalTaskNum}", dialOverview.getTotalCount());
        replaceMap.put("${normalTaskNum}", dialOverview.getNormalCount());
        replaceMap.put("${brokenTaskNum}", dialOverview.getBrokenCount());
        replaceMap.put("${degTaskNum}", dialOverview.getDegCount());
        replaceMap.put("${normalTaskNum2}", dialOverview.getNormalCount() == 0 ? -1 : dialOverview.getNormalCount());
        replaceMap.put("${brokenTaskNum2}", dialOverview.getBrokenCount() == 0 ? -1 : dialOverview.getBrokenCount());
        replaceMap.put("${degTaskNum2}", dialOverview.getDegCount() == 0 ? -1 : dialOverview.getDegCount());
        replaceMap.put("${normalRate}", dialOverview.getNormalCountRate());
        replaceMap.put("${brokenRate}", dialOverview.getBrokenCountRate());
        replaceMap.put("${degRate}", dialOverview.getDegCountRate());
        String destFolder = targetPathStr + File.separator + "bmap";
        FileUtils.copyAndReplaceFolder(new File(templateBMapPath), new File(destFolder), replaceMap);

        ImageUtils.generateImage(destFolder + File.separator + "bmap_" + LanguageUnits.getLocale().getLanguage() + ".html", destFolder + File.separator + "bmap.jpg", destFolder + File.separator + "bmap_cut" + type.getValue() + ".jpg", true, toolPath);
        return destFolder + File.separator + "bmap_cut" + type.getValue() + ".jpg";
    }

    private WifiOverViewData getWifiOverview(DataTypeEnum wifi, GenerateReportQuery query, List<Integer> orgIds) {
        // TODO 郑兴泉
        WifiOverViewData overViewData = new WifiOverViewData();
        // 初始化数据
        overViewData.init();
        // 所有的数据数据
        List<WifiCheckReportDetailsData> wifiDetailsList = getWifiAllInfo(orgIds, query);
        if (CollectionUtils.isEmpty(wifiDetailsList)) {
            logger.info("没有查询到Wifi数据，统计占比为 0 ");
            return overViewData;
        }
        //已经和需求确认过： 评论等级 统计的是 wifi 分析里面的 体验等级 的数据
        // 获取等级数据
        Map<String, String> wifiUserExperience = getWifiUserExperience();
        List<WifiCalculationProportionObject.WifiCalculationProportion> result =
                wifiDetailsList.stream().map(detailsData -> {
                    WifiCalculationProportionObject.WifiCalculationProportion calculationProportion
                            = new WifiCalculationProportionObject.WifiCalculationProportion();
                    BigDecimal latency = null;
                    if (StringUtils.isNotBlank(detailsData.getLatency())) {
                        latency = new BigDecimal(detailsData.getLatency());
                    }
                    calculationProportion.setLatency(latency);
                    // 下载速率 优先取 内网下载速率，内网下载速率不存在的时候，再取外网的下载速率
                    calculationProportion.setDownAvgSpeed(WifiReportUtils.toMbps(detailsData.getDownAvgSpeed()));
                    return calculationProportion;
                }).collect(Collectors.toList());

        WifiCalculationProportionObject wifiCalculationProportionObject = new WifiCalculationProportionObject(wifiUserExperience, result);
        List<WifiCalculationProportionObject.PieChartData> userExperienceLevel = wifiCalculationProportionObject.getUserExperienceLevel();

        // 总数
        overViewData.setTotalCount(wifiDetailsList.size());
        // 总比例数据
        double percentageRateTotal = 0.0;
        for (WifiCalculationProportionObject.PieChartData pieChartData : userExperienceLevel) {
            Double percentageRate = 0.0;
            // 比例计算值
            String percentageStr = pieChartData.getValue().toString();
            if (StringUtils.isNotBlank(percentageStr)) {
                percentageRate = Double.valueOf(percentageStr);
            }
            if (Objects.equals(WifiReportUtils.getWifiBad(), pieChartData.getLabel())) {
                // 差
                overViewData.setLossCount(pieChartData.getCount());
                overViewData.setLossRate(percentageRate);
                percentageRateTotal += percentageRate;
            } else if (Objects.equals(WifiReportUtils.getWifiCommonly(), pieChartData.getLabel())) {
                // 中
                overViewData.setMiddleCount(pieChartData.getCount());
                overViewData.setMiddleRate(percentageRate);
                percentageRateTotal += percentageRate;
            } else if (Objects.equals(WifiReportUtils.getWifiFairly(), pieChartData.getLabel())) {
                // 良
                overViewData.setFineCount(pieChartData.getCount());
                overViewData.setFineRate(percentageRate);
                percentageRateTotal += percentageRate;
            } else if (Objects.equals(WifiReportUtils.getWifiGood(), pieChartData.getLabel())) {
                // 优
                overViewData.setGoodCount(pieChartData.getCount());
                overViewData.setGoodRate(percentageRate);
                percentageRateTotal += percentageRate;
            }
        }
        // 如果所有的 比例 加起来 大于 100 了，就需要重新计算了
        if (100D - percentageRateTotal != 0.0D) {
            if (overViewData.getGoodCount() > 0) {
                // 优
                overViewData.setGoodRate((10000 - (overViewData.getFineRateInt() + overViewData.getMiddleRateInt() + overViewData.getLossRateInt())) / 100D);
            } else if (overViewData.getFineCount() > 0) {
                // 良
                overViewData.setFineRate((10000 - (overViewData.getGoodRateInt() + overViewData.getMiddleRateInt() + overViewData.getLossRateInt())) / 100D);
            } else if (overViewData.getMiddleCount() > 0) {
                // 中
                overViewData.setMiddleRate((10000 - (overViewData.getGoodRateInt() + overViewData.getFineRateInt() + overViewData.getLossRateInt())) / 100D);
            } else if (overViewData.getLossCount() > 0) {
                // 差
                overViewData.setLossRate((10000 - (overViewData.getGoodRateInt() + overViewData.getMiddleRateInt() + overViewData.getFineRateInt())) / 100D);
            }
        }
        return overViewData;
    }

    /**
     * 获取wifi配置信息
     *
     * @param orgIds
     * @return
     */
    private List<WifiInfoData> getWifiInfo(List<Integer> orgIds, GenerateReportQuery query) {
        // TODO 郑兴泉
        // 所有的数据数据
        List<WifiInfoData> result = Lists.newLinkedList();
        List<WifiCheckReportDetailsData> wifiDetailsList = getWifiAllInfo(orgIds, query);
        if (CollectionUtils.isEmpty(wifiDetailsList)) {
            return Collections.EMPTY_LIST;
        }
        // 按照创建时间从小到大（正序）排序，去前面50条数据
        Collections.sort(wifiDetailsList, (o1, o2) -> {
            Long startTime = o1.getStartTime();
            Long startTime2 = o2.getStartTime();
            return startTime.compareTo(startTime2);
        });
        // 取前面50条数据
        if (wifiDetailsList.size() > 50) {
            List<List<WifiCheckReportDetailsData>> partition = Lists.partition(wifiDetailsList, 50);
            wifiDetailsList = partition.get(0);
        }
        // 序号
        int index = 1;
        for (WifiCheckReportDetailsData wifiCheckReportDetailsData : wifiDetailsList) {
            WifiInfoData infoData = new WifiInfoData();
            infoData.setSSID(wifiCheckReportDetailsData.getSsid());
            infoData.setName(wifiCheckReportDetailsData.getName());
            infoData.setOrgName(wifiCheckReportDetailsData.getOrgName());
            infoData.setOrder(index++);
            result.add(infoData);
        }
        return result;
    }


    /**
     * 获取wifi配置信息
     *
     * @param orgIds
     * @return
     */
    private List<WifiCheckReportDetailsData> getWifiAllInfo(List<Integer> orgIds, GenerateReportQuery query) {
        GenerateReportQuery generateReportQuery = new GenerateReportQuery();
        BeanUtils.copyProperties(query, generateReportQuery);
        if (Objects.nonNull(generateReportQuery.getStartTime())) {
            generateReportQuery.setStartTime(generateReportQuery.getStartTime() * 1000);
        }
        if (Objects.nonNull(generateReportQuery.getEndTime())) {
            generateReportQuery.setEndTime(generateReportQuery.getEndTime() * 1000);
        }
        int count = generateReportWifiMapper.countBySelective(generateReportQuery, orgIds);
        if (count <= 0) {
            return Collections.EMPTY_LIST;
        }
        // 单位数据缓存
        Map<Integer, String> orgDataCacheMap = new HashMap<>(50);
        List<Org> orgList = orgQueryService.queryAllOrg();
        if (!CollectionUtils.isEmpty(orgList)) {
            orgDataCacheMap = orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName));
        }
        // 所有的数据数据
        List<WifiCheckReportDetailsData> result = Lists.newLinkedList();
        int totalPage = PageUtil.totalPage(count, QUERY_PAGE_SIZE);
        for (int pageNumber = 0; pageNumber < totalPage; pageNumber++) {
            PageBounds pageBounds = new PageBounds(pageNumber + 1, QUERY_PAGE_SIZE);
            PageList<WifiCheckReportDetailsPO> pageList = generateReportWifiMapper.selectExtDateBySelective(generateReportQuery, orgIds, pageBounds);
            if (CollectionUtils.isEmpty(pageList)) {
                continue;
            }
            // 转换
            for (WifiCheckReportDetailsPO detailsPO : pageList) {
                detailsPO.setOrgName(orgDataCacheMap.getOrDefault(detailsPO.getOrgId(), ""));
                WifiAnalysisParamCheck.toWifiCheckReportDetailsData(detailsPO.getExtData()).forEach(wifiCheckReportDetailsData -> {
                    wifiCheckReportDetailsData.setOrgId(detailsPO.getOrgId());
                    wifiCheckReportDetailsData.setOrgName(detailsPO.getOrgName());
                    result.add(wifiCheckReportDetailsData);
                });
            }
        }
        return result;
    }


    private List<GroupInfoData> getGroupInfoData(DataTypeEnum dataType, GenerateReportQuery query, List<Integer> queryTaskIdList, Set<Integer> idSet) {
        List<GroupInfoData> resultList = new ArrayList<>();

        //获取所有的groupId
        List<Integer> groupIds = query.getGroupIds() == null || query.getGroupIds().size() == 0 ? generateReportMapper.getGroupIds(query.getOrgIds()) : query.getGroupIds();

        //获取分组与id的关联关系
        List<GroupIdData> groupIdList;
        if (dataType == DataTypeEnum.REPEAT) {
            groupIdList = findRepeatGroupInfo(queryTaskIdList, groupIds);
        } else {
            groupIdList = generateReportMapper.getDialGroupIdList(query, queryTaskIdList, groupIds);
        }
        for (GroupIdData groupIdData : groupIdList) {
            String[] taskIdArr = groupIdData.getTaskIdStr().split(",");
            List<Integer> taskIdList = new ArrayList<>();
            for (String s : taskIdArr) {
                try {
                    taskIdList.add(Integer.parseInt(s));
                } catch (Exception e) {
                    System.out.println(e.getMessage());
                }
            }
            idSet.addAll(taskIdList);
            groupIdData.setTaskIdList(taskIdList);
        }
        int i = 1;
        for (GroupIdData groupIdData : groupIdList) {
            List<Integer> selfTaskIdList = groupIdData.getTaskIdList();
            List<AlarmCountData> brokenCountDataList = generateReportMapper.getAlarmCount(query, Collections.singletonList(1), selfTaskIdList, dataType.getValue());
            List<AlarmCountData> degCountDataList = generateReportMapper.getAlarmCount(query, Arrays.asList(2, 3), selfTaskIdList, dataType.getValue());
            //获取中断及劣化的数量
            List<Integer> brokenTaskIdList = brokenCountDataList.stream().map(AlarmCountData::getTaskId).collect(Collectors.toList());
            List<Integer> degTaskIdList = brokenCountDataList.stream().map(AlarmCountData::getTaskId).collect(Collectors.toList());
            Set<Integer> errorTaskIdList = new HashSet<>();
            int brokenCount = brokenTaskIdList.size();
            int degCount = degCountDataList.size();
            errorTaskIdList.addAll(brokenTaskIdList);
            errorTaskIdList.addAll(degTaskIdList);
            int errorCount = errorTaskIdList.size();
            int totalCount = groupIdData.getTaskIdList().size();
            int normalCount = totalCount - errorCount;
            double normalRate = (int) (normalCount * 10000 / totalCount) / 100.0;
            double brokenRate = (int) (brokenCount * 10000 / totalCount) / 100.0;
            double degRate = (int) (degCount * 10000 / totalCount) / 100.0;
            GroupInfoData data = new GroupInfoData();
            data.setOrder(i);
            data.setGroupName(groupIdData.getGroupName());
            data.setTotalCount(totalCount);
            data.setNormalText(normalCount + "/" + normalRate + "%");
            data.setBrokenText(brokenCount + "/" + brokenRate + "%");
            data.setLossText(degCount + "/" + degRate + "%");
            resultList.add(data);
            i++;
        }
        if (resultList.size() > 10) {
            resultList = resultList.subList(0, 10);
        }
        return resultList;
    }

    private List<GroupIdData> findRepeatGroupInfo(List<Integer> queryTaskIdList, List<Integer> groupIds) {
        List<RepeatIdData> repeatIdDataList = generateReportMapper.getRepeatGroupInfo(queryTaskIdList);
        repeatIdDataList.forEach(it -> {
            if (it.getGroupId() != null) {
                String[] idArr = it.getGroupId().split(",");
                for (int i = 0; i < idArr.length; i++) {
                    try {
                        Integer groupId = Integer.parseInt(idArr[i]);
                        if (groupIds.contains(groupId)) {
                            it.getGroupIdList().add(groupId);
                        }
                    } catch (Exception e) {

                    }
                }
            }
        });
        Map<Integer, GroupIdData> map = new HashMap<>();
        for (RepeatIdData repeatIdData : repeatIdDataList) {
            if (repeatIdData.getGroupIdList().size() == 0) {
                continue;
            }
            for (Integer groupId : repeatIdData.getGroupIdList()) {
                if (!map.containsKey(groupId)) {
                    GroupIdData gData = new GroupIdData();
                    gData.setGroupId(groupId);
                    gData.setTaskIdList(new ArrayList<>());
                    gData.setGroupName(generateReportMapper.getGroupName(groupId));
                    map.put(groupId, gData);
                }
                GroupIdData gData = map.get(groupId);
                gData.getTaskIdList().add(groupId);
                gData.setTaskIdStr(gData.getTaskIdStr() == null ? groupId.toString() : (gData.getTaskIdStr() + "," + groupId));
            }
        }
        return new ArrayList<>(map.values());
    }


    // TODO 暂时这样写，后面在优化，现在没时间
    private void getOperatorExtendData(List<SpecialTaskInfoExtendData> operator) {

        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (CollectionUtils.isEmpty(internationOperatorList)) {
            return;
        }
        Map<String, String> operatorMap = new HashMap<>(10);
        for (DataTable dataTable : internationOperatorList) {
            operatorMap.put(dataTable.getValue(), dataTable.getLable());
        }

        for (SpecialTaskInfoData specialTaskInfoData : operator) {
            specialTaskInfoData.setOperator(operatorMap.getOrDefault(specialTaskInfoData.getOperator(), ""));
        }
    }

    private void getOperator(List<SpecialTaskInfoData> operator) {
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (CollectionUtils.isEmpty(internationOperatorList)) {
            return;
        }
        Map<String, String> operatorMap = new HashMap<>(10);
        for (DataTable dataTable : internationOperatorList) {
            operatorMap.put(dataTable.getValue(), dataTable.getLable());
        }

        for (SpecialTaskInfoData specialTaskInfoData : operator) {
            specialTaskInfoData.setOperator(operatorMap.getOrDefault(specialTaskInfoData.getOperator(), ""));
        }
    }

    /**
     * 计算出专线流量top10
     *
     * @param specialTaskInfoDataList
     * @param orgIds
     * @return
     */
    private List<SpecialFlowTopData> getSpecialFlowTop(List<SpecialTaskInfoData> specialTaskInfoDataList,
                                                       List<Integer> orgIds, GenerateReportQuery query) {

        //流量拥塞主要查询拥塞告警
        List<FlowAlarmData> alarmDataList = generateReportMapper.getFlowAlarmList(query, null, orgIds);
        if (CollectionUtils.isEmpty(alarmDataList)) {
            logger.info("计算出专线流量top10---没有查询到专线对应的流量拥塞告警信息");
            return Collections.EMPTY_LIST;
        }
        List<Integer> taskIds = alarmDataList.stream().map(FlowAlarmData::getTaskId).distinct().collect(Collectors.toList());
        // 这里重新写个方法进行查询，主要查询专线的 下行带宽和专线名称
        List<SpecialTaskInfoExtendData> specialTaskInfo = generateReportSpecialMapper.getSpecialTaskInfo(orgIds, taskIds);
        getOperatorExtendData(specialTaskInfo);
        if (CollectionUtils.isEmpty(specialTaskInfo)) {
            logger.info("计算出专线流量top10---没有查询到专线数据");
            return Collections.EMPTY_LIST;
        }
        List<SpecialAlarmData> specialAlarmData = generateReportSpecialMapper.querySpecialAlarm(query, orgIds, taskIds);
        if (CollectionUtils.isEmpty(specialAlarmData)) {
            specialAlarmData = Lists.newLinkedList();

        }
        // 缓存数据
        List<Integer> specialAlarmDataList = specialAlarmData.stream().map(SpecialAlarmData::getTaskId).collect(Collectors.toList());
        Map<Integer, SpecialTaskInfoExtendData> specialTaskInfoDataCacheMap =
                specialTaskInfo.stream().collect(Collectors.toMap(SpecialTaskInfoExtendData::getTaskId, t -> t));

        return alarmDataList.stream().map(flowAlarmData -> {
            SpecialFlowTopData specialFlowTopData = new SpecialFlowTopData();

            String startTime = DateUtil.secondToDate(flowAlarmData.getStartTime());
            String endTime = localeMessage.getMessage("analysis.toDate");
            Date endDate, startDate = DateUtil.secondToDateTime(flowAlarmData.getStartTime());
            if (Objects.nonNull(flowAlarmData.getRecoveryTime())) {
                endTime = DateUtil.secondToDate(flowAlarmData.getRecoveryTime());
                endDate = DateUtil.secondToDateTime(flowAlarmData.getRecoveryTime());
            } else {
                endDate = new Date();
            }
            // 时间
            specialFlowTopData.setTime(String.format("%s-%s", startTime, endTime));
            // 拥塞时长
            specialFlowTopData.setBusyTime(DateUtil.getDatePoor(endDate, startDate));
            // 专线信息
            SpecialTaskInfoExtendData specialTaskInfoExtendData = specialTaskInfoDataCacheMap.get(flowAlarmData.getTaskId());
            if (Objects.nonNull(specialTaskInfoExtendData)) {
                specialFlowTopData.setSpecialName(StringUtils.defaultIfBlank(specialTaskInfoExtendData.getName(), ""));
                specialFlowTopData.setBandWith(StringUtils.defaultIfBlank(specialTaskInfoExtendData.getDownBandwidth(), ""));
                specialFlowTopData.setOperator(StringUtils.defaultIfBlank(specialTaskInfoExtendData.getOperator(), ""));
                // 是否故障
                specialFlowTopData.setAlarm(specialAlarmDataList.contains(specialTaskInfoExtendData.getTaskId()) ? YesAndNoEnum.YES.lable() : YesAndNoEnum.NO.lable());
            } else {
                specialFlowTopData.setSpecialName("");
                specialFlowTopData.setBandWith("");
                specialFlowTopData.setOperator("");
                // 是否故障
                specialFlowTopData.setAlarm(BaseConstant.STRING_NO);
            }
            return specialFlowTopData;
        }).collect(Collectors.toList());
    }

    private List<CaseData> getCaseData(GenerateReportQuery query, List<Integer> dialTopList, List<Integer> repeatTopList, List<Integer> specialTopList, AlarmTypeEnum alarmType, Map<Integer, List<Integer>> idMap, List<AlarmData> alarmDataList) {
        //首先获取时间段内所有的故障
        System.out.println("alarmType:" + alarmType);
        {

            alarmDataList = alarmDataList.stream().filter(it -> idMap.containsKey(it.getTaskType()) && idMap.get(it.getTaskType()).contains(it.getTaskId())).collect(Collectors.toList());
        }
        //中继/专线，先扣分30
        //计算断续问题
        for (AlarmData alarmData : alarmDataList) {
            //中继/专线，先扣分30
            if (!alarmData.getTaskType().equals(DataTypeEnum.DIAL.getValue())) {
                alarmData.setScore(alarmData.getScore() - 30);
            }
            //是否在top10中，不在的话再扣分10
            if (alarmData.getTaskType().equals(DataTypeEnum.DIAL.getValue())) {
                if (!dialTopList.contains(alarmData.getTaskId())) {
                    alarmData.setScore(alarmData.getScore() - 10);
                }
            } else if (alarmData.getTaskType().equals(DataTypeEnum.REPEAT.getValue())) {
                if (!repeatTopList.contains(alarmData.getTaskId())) {
                    alarmData.setScore(alarmData.getScore() - 10);
                }
            } else if (alarmData.getTaskType().equals(DataTypeEnum.SPECIAL.getValue())) {
                if (!specialTopList.contains(alarmData.getTaskId())) {
                    alarmData.setScore(alarmData.getScore() - 10);
                }
            }
            //计算运行时长相关的
            calRunTime(alarmData);
        }
        //以上计算了 断续/周期数/top10
        //判断大于60分的还有多少任务，是否够6个
        int passCount = (int) alarmDataList.stream().filter(it -> it.getScore() > 60).count();
        if (passCount > 6) {
            alarmDataList = alarmDataList.stream().filter(it -> it.getScore() > 60).collect(Collectors.toList());
        } else {
            //不够的话只丢掉为0的
            alarmDataList = alarmDataList.stream().filter(it -> it.getScore() > 0).collect(Collectors.toList());
        }
        List<Integer> taskIdList = alarmDataList.stream().map(AlarmData::getTaskId).collect(Collectors.toList());
        List<TaskInfoData> taskInfoList = generateReportMapper.getTaskInfoList(taskIdList);
        Map<String, TaskInfoData> taskInfoMap = new HashMap<>();
        for (TaskInfoData taskInfoData : taskInfoList) {
            taskInfoMap.put(taskInfoData.getTaskId() + "_" + taskInfoData.getTaskType(), taskInfoData);
        }
        //处理波形及流量趋势，故障节点类型，*号节点扣分
        handleOther(alarmDataList, taskInfoMap, alarmType);
        //处理完毕后，根据分数排序
        alarmDataList.sort(Comparator.comparing(AlarmData::getScore).reversed());
        //取出70分以上的数据
        List<AlarmData> topAlarmDataList = alarmDataList.stream().filter(it -> it.getScore() > 70).collect(Collectors.toList());
        if (topAlarmDataList.size() < caseCount) {
            List<Integer> idList = topAlarmDataList.stream().map(AlarmData::getId).collect(Collectors.toList());
            List<AlarmData> topList = alarmDataList.stream().filter(it -> !idList.contains(it.getId())).collect(Collectors.toList());
            if (topList.size() > caseCount - topAlarmDataList.size()) {
                topAlarmDataList.addAll(topList.subList(0, caseCount - topAlarmDataList.size()));
            } else {
                topAlarmDataList.addAll(topList);
            }
        }
        //取出发生在中间的任务
        List<AlarmData> middleDataList = topAlarmDataList.stream().filter(it -> !it.isDestFlag()).collect(Collectors.toList());
        //取出发生在目标的任务
        List<AlarmData> destDataList = topAlarmDataList.stream().filter(AlarmData::isDestFlag).collect(Collectors.toList());
        //结论list
        Set<String> resultIdList = new HashSet<>();
        List<AlarmData> resultList = new ArrayList<>();
        setResultList(resultList, middleDataList, resultIdList);
        setResultList(resultList, destDataList, resultIdList);
        if (resultList.size() < caseCount) {
            List<Integer> alarmIdList = resultList.stream().map(AlarmData::getId).collect(Collectors.toList());
            int diffCount = caseCount - resultList.size();
            List<AlarmData> otherList = topAlarmDataList.stream().filter(it -> !alarmIdList.contains(it.getId())).collect(Collectors.toList());
            if (otherList.size() > diffCount) {
                resultList.addAll(otherList.subList(0, diffCount));
            } else {
                resultList.addAll(otherList);
            }
        }
        //现在开始做caseData
        return generateCaseData(resultList, taskInfoMap, query);
    }

    private void setResultList(List<AlarmData> resultList, List<AlarmData> dataList, Set<String> resultIdList) {
        int caseHalfCount = caseCount / 2;
        int addCount = 0;
        for (AlarmData alarmData : dataList) {
            String key = alarmData.getTaskId() + "_" + alarmData.getTaskType();
            if (!resultIdList.contains(key)) {
                resultList.add(alarmData);
                resultIdList.add(key);
                addCount++;
                if (addCount >= caseHalfCount) {
                    break;
                }
            }
        }
    }

    private static final char[] cnArr = new char[]{'一', '二', '三', '四', '五', '六', '七', '八', '九'};

    private static final SimpleDateFormat sdfMin = new SimpleDateFormat("yyyy/MM/dd HH:mm:ss");

    private List<CaseData> generateCaseData(List<AlarmData> alarmDataList, Map<String, TaskInfoData> taskInfoMap, GenerateReportQuery query) {
        List<CaseData> resultList = new ArrayList<>();
        int i = 0;
        for (AlarmData alarmData : alarmDataList) {
            CaseData caseData = new CaseData();
            String dataType2 = "interrupt";
            String dataType = localeMessage.getMessage("alarmList.interrupt");
            if (alarmData.getAlarmType().equals(AlarmTypeEnum.DELAY.getValue())) {
                dataType = localeMessage.getMessage("alarmList.LatencyDegradation");
                dataType2 = "delay";
            } else if (alarmData.getAlarmType().equals(AlarmTypeEnum.PACKET_LOSS.getValue())) {
                dataType = localeMessage.getMessage("alarmList.PLD");
                dataType2 = "packloss";
            }
            String beforeName = localeMessage.getMessage("analysis.probe");
            if (alarmData.getTaskType() == DataTypeEnum.REPEAT.getValue()) {
                beforeName = localeMessage.getMessage("analysis.LocalDeviceName");
            } else if (alarmData.getTaskType() == DataTypeEnum.SPECIAL.getValue()) {
                beforeName = localeMessage.getMessage("analysis.AII");
            }
            String afterName = localeMessage.getMessage("analysis.Target");
            if (alarmData.getTaskType() == DataTypeEnum.REPEAT.getValue()) {
                afterName = localeMessage.getMessage("analysis.PeerDeviceName");
            } else if (alarmData.getTaskType() == DataTypeEnum.SPECIAL.getValue()) {
                afterName = localeMessage.getMessage("analysis.ZsideInternet");
            }
            TaskInfoData taskInfo = taskInfoMap.get(alarmData.getTaskId() + "_" + alarmData.getTaskType());
            //查询alarmCount
            Integer alarmCount = generateReportMapper.getAlarmCountByTask(taskInfo.getTaskId(), taskInfo.getTaskType(), alarmData.getAlarmType(), query);
            String topDesc = localeMessage.getMessage("analysis.Case") + (i + 1) + ":";
            topDesc += beforeName + taskInfo.getSrcIp() + localeMessage.getMessage("analysis.to") + afterName + taskInfo.getDestIp() + (taskInfo.getDestName() == null ? "" : "(" + taskInfo.getDestName() + ")") + "，" + dataType + localeMessage.getMessage("analysis.StartingTime") + sdfMin.format(new Date(alarmData.getAlarmStartTime() * 1000));
            String desc = "1)" + beforeName + taskInfo.getSrcIp() + localeMessage.getMessage("analysis.to") + afterName + taskInfo.getDestIp() + (taskInfo.getDestName() == null ? "" : "(" + taskInfo.getDestName() + ")")
                    + localeMessage.getMessage("analysis.exist") + sdfMin.format(new Date(alarmData.getAlarmStartTime() * 1000)) + localeMessage.getMessage("analysis.BTOP") + dataType + localeMessage.getMessage("analysis.continued") + calcTimeStr((int) (alarmData.getAlarmRecoveryTime() - alarmData.getAlarmStartTime())) + (alarmData.getAlarmType().equals(AlarmTypeEnum.DELAY.getValue()) ? localeMessage.getMessage("analysis.TheDelayReaches") + alarmData.getMaxDelay() + "ms；" : "");
            ;
            caseData.setOrder(i + 1);
            caseData.setDesc(desc);
            caseData.setTopDesc(topDesc);
            caseData.setLastDesc(localeMessage.getMessage("analysis.2TTIWTMP") + dataType + localeMessage.getMessage("analysis.Cumulatively") + alarmCount + localeMessage.getMessage("analysis.TIIRTITTARL"));
            caseData.setImgPath(generateImage(alarmData, caseData.getOrder(), taskInfo, dataType2, query, caseData));
            if(caseData.getImgPath() == null){
                System.out.println(1);
            } else {
                resultList.add(caseData);
            }
            i++;
        }
        return resultList;
    }


    private String generateImage(AlarmData alarmData, int order, TaskInfoData taskInfo, String dataType, GenerateReportQuery query, CaseData caseData) {
        //获取告警ip
        String alarmIp = generateReportMapper.getAlarmIp(alarmData.getEventId());
        String alarmPreIp = generateReportMapper.getAlarmPreIp(alarmData.getEventId());
        //创建文件夹
        String targetName = dataType + "_case_" + order;
        String targetPath = targetPathStr + File.separator + targetName + File.separator + targetName;
        //这里生成的都是趋势图
        //列表数据直接由工具类替换，没有复杂文本，不需要单独生成
        String eventRoutPath = generateReportMapper.getEventRoutePath(alarmData.getId());
        //生成拓扑数据
        JSONArray routeArr = new JSONArray();
        JSONObject srcJson = new JSONObject();
        srcJson.put("type", 1);
        srcJson.put("ip", taskInfo.getSrcIp());
        routeArr.add(srcJson);
        if(eventRoutPath == null){
            return null ;
        }
        routeArr.addAll(JSONArray.parseArray(eventRoutPath));
        String destIp = routeArr.getJSONObject(routeArr.size() - 1).getString("ip");
        if (!destIp.equals(taskInfo.getDestIp())) {
            JSONObject destJson = new JSONObject();
            destJson.put("type", taskInfo.getDestIp().equals(alarmIp) ? 3 : 1);
            destJson.put("ip", taskInfo.getDestIp());
            routeArr.add(destJson);
        }
        // 拼接虚拟节点数据
        // 先查询当前虚拟节点是否有采集的目标IP
        // 是否最后一条目标中断，取消显示的 红叉 显示
        boolean isInterruptError = false;
        if (!CollectionUtils.isEmpty(routeArr)) {
            JSONObject destIpJsonObject = routeArr.getJSONObject(routeArr.size() - 1);
            // 查询设备名称
            String ip = StringUtils.defaultIfBlank(destIpJsonObject.getString("ip"), "");
            VirtualHostNodeQuery deviceNameQuery = new VirtualHostNodeQuery();
            deviceNameQuery.setOrgIds(query.getOrgIds());
            deviceNameQuery.setIps(Lists.newArrayList(ip));
            deviceNameQuery.setLinkId(alarmData.getRouteId());
            NodeIpDeviceName virtualHostNode = trendAnalysisRestTemplateAware.postVirtualNode(deviceNameQuery);
            // 先找到目标IP的数据记录，然后把目标IP的数据赋值给 虚拟节点的信息。
            if (virtualHostNode != null) {
                Integer type = destIpJsonObject.getInteger("type");
                isInterruptError = (type == 3 || type == 7);
                // 克隆一个一摸一样的目标节点，拼接在 routeArr 的 ip 前面。
                JSONObject clone = (JSONObject) destIpJsonObject.clone();
                clone.put("virtualNode", 1);
                clone.put("virtualName", virtualHostNode.getDeviceName());
                // 先设置一个无效的IP，后面好区分
                clone.put("ip", STRING_INVALID);
                routeArr.add(routeArr.size() - 1, clone);
            }
        }

        //找出起始点与结束点
        int startIndex = 0;
        int endIndex = routeArr.size();
        if (routeArr.size() > 7) {
            int alarmIndex = -1;
            //找出告警ip在第几个
            for (int i = 0; i < routeArr.size(); i++) {
                JSONObject nodeJson = routeArr.getJSONObject(i);
                String ip = nodeJson.getString("ip");
                if (ip.equals(alarmIp)) {
                    alarmIndex = i;
                    break;
                }
            }
            int supp = Math.max(4 - (routeArr.size() - alarmIndex), 0);
            if (alarmIndex > 3) {
                startIndex = alarmIndex - 3 - supp;
            }
            endIndex = Math.min(routeArr.size(), startIndex + 7);
        }
//        endIndex = Math.min(routeArr.size()-1,endIndex);
        StringBuilder topoHtmlStr = new StringBuilder();
        boolean grey = false;
        String gatherCode = generateReportMapper.findGatherCodeBy(taskInfo.getTaskId());
        Map<String, Integer> layerMap = handleLinkDeviceTypeMap(alarmData.getRouteId());
        //查询所有的专线信息
        List<String> specialIpList = generateReportMapper.getSpecialIpList(alarmData.getRouteId());
        boolean afterF = false;

        for (int i = startIndex; i < endIndex; i++) {
            JSONObject nodeJson = routeArr.getJSONObject(i);
            String ip = nodeJson.getString("ip");
            boolean f = ip.trim().equals("*");
            Integer type = nodeJson.getInteger("type");

            // 是否是虚拟节点
            Integer virtualNode = -1;
            if (nodeJson.get("virtualNode") != null) {
                virtualNode = nodeJson.getInteger("virtualNode");
            }
            if (i != startIndex) {
                String lineStr = lineBoxTemplate;
                String specialFlag = "";
                if (specialIpList.contains(ip)) {
                    specialFlag = localeMessage.getMessage("alarmList.dedicatedLine");
                }
                Double delay = nodeJson.containsKey("delay") ? nodeJson.getDouble("delay") : null;
                Double loss = nodeJson.containsKey("absLoseRate") ? nodeJson.getDouble("absLoseRate") : null;
                if (delay != null) {
                    BigDecimal b = new BigDecimal(delay);
                    delay = b.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                }
                if (loss != null) {
                    BigDecimal b = new BigDecimal(loss * 100);
                    loss = b.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                }
                lineStr = lineStr.replace("${delay}", type == 3 || f || afterF ? "" : (grey || delay == null || delay < 0 ? "--" : delay < 1 ? "&lt;1ms" : (delay.toString() + "ms")));
                lineStr = lineStr.replace("${loss}", type == 3 || f || afterF ? "" : (grey || loss == null || loss < 0 ? "--" : (loss.toString() + "%")));
                String lineColor = "#00FFEE";
                if (type == 3 || type == 7) {
                    lineColor = "#fd341f";
                } else if (type == 4 || type == 5) {
                    lineColor = "#FFA212";
                } else if (type == 8) {
                    lineColor = "#fd341f";
                } else if (type == 9) {
                    lineColor = "#FFA212";
                } else if (grey) {
                    lineColor = "#5695c8";
                }
                lineStr = lineStr.replace("${lineColor}", lineColor);
                if (StringUtils.isNotBlank(specialFlag)) {
                    // 如果当前是 专线，并且是 虚拟节点，就取消专线的显示
                    if (virtualNode == 1) {
                        specialFlag = "";
                    }
                }
                lineStr = lineStr.replace("${specialFlag}", specialFlag);
                if (type == 3 || type == 7) {
                    // 目标不中断
                    if (!isInterruptError) {
                        lineStr = lineStr.replace("${breakLine}", breakLine);
                    } else {
                        lineStr = lineStr.replace("${breakLine}", "");
                    }
                } else {
                    lineStr = lineStr.replace("${breakLine}", "");
                }
//                lineStr = lineStr.replace("${breakLine}", type == 3 || type == 7 ? breakLine : "");
                topoHtmlStr.append(lineStr);
            }
            String topoStr = topologyBoxTemplate;
            String srcFlag = "";
            if (i == 0) {
                srcFlag = localeMessage.getMessage("analysis.source");
            } else if (i == (routeArr.size() - 1)) {
                srcFlag = localeMessage.getMessage("analysis.Purpose");
            }
            // 获取设备名称
            String deviceName = null;
            if (virtualNode == 1) {
                deviceName = nodeJson.getString("virtualName");
                nodeJson.put("ip", "*");
            } else {
                deviceName = getDeviceName(gatherCode, ip, query.getOrgIds(), alarmData.getRouteId());
            }
            if (deviceName != null && !deviceName.equals("")) {
                srcFlag = deviceName + srcFlag;
            }
            topoStr = topoStr.replace("${srcFlag}", srcFlag);
            topoStr = topoStr.replace("${srcIp}", nodeJson.getString("ip"));
            String iconStr = "icon-";
            if (i == 0) {
                iconStr += "source";
            } else if (i == routeArr.size() - 1) {
                iconStr += "server";
            } else if (layerMap.containsKey(ip)) {
                iconStr += "two";
            } else {
                if (virtualNode == 1) {
                    //
                    iconStr += "virtual";
                } else {
                    iconStr += "route";
                }
            }
            iconStr += "-";
            if (grey) {
                iconStr += "grey";
            } else if (type == 3) {
                iconStr += "red";
            } else if (type == 4 || type == 5) {
                iconStr += "yellow";
            } else {
                iconStr += "blue";
            }
            topoStr = topoStr.replace("${iconClass}", iconStr);
            topoHtmlStr.append(topoStr);
            if (alarmData.getAlarmType() == 1 && ip.equals(alarmIp)) {
                grey = true;
            }
            afterF = f;
        }
        //获取原始数据
        String tableName = DynamicTableContext.genTraceDataTableName(alarmData.getTaskId(), alarmData.getRouteId(), alarmData.getTaskType());
        List<RawData> rawDataList = generateReportClickMapper.getRawDataList(tableName, alarmIp, alarmData.getRouteId(), alarmData.getQueryStartTime(), alarmData.getQueryEndTime());
        int delayMax = rawDataList.size() > 0 ? 0 : 100;
        for (RawData rawData : rawDataList) {
            if (rawData.getDelay() > delayMax) {
                delayMax = (int) rawData.getDelay();
            }
        }
        delayMax += 1;
        int errorStart = 0;
        int errorEnd = 0;
        if (rawDataList.size() > 0 && rawDataList.get(0).getReportTime() > alarmData.getAlarmStartTime()) {
            //加一个startTime的数据
            RawData firstData = new RawData();
            firstData.setDelay(-1);
            firstData.setReportTime(alarmData.getAlarmStartTime());
            firstData.setPackLoss(-1);
            rawDataList.add(0, firstData);
        }
        JSONArray packLossArr = new JSONArray();
        JSONArray delayArr = new JSONArray();
        int i = 0;
        Long beforeTime = null;
        for (RawData rawData : rawDataList) {
            if (beforeTime != null) {
                if (rawData.getReportTime() - beforeTime > taskInfo.getInterval()) {
                    Integer diff = (int) (rawData.getReportTime() - beforeTime);
                    for (int j = 0; j < diff / taskInfo.getInterval() - 1; j++) {
                        JSONArray singlePackArr = new JSONArray();
                        JSONArray singleDelayArr = new JSONArray();
                        singleDelayArr.add(sdfMin.format(new Date((beforeTime + (long) taskInfo.getInterval() * (j + 1)) * 1000)));
                        singlePackArr.add(sdfMin.format(new Date((beforeTime + (long) taskInfo.getInterval() * (j + 1)) * 1000)));
                        singleDelayArr.add("");
                        singlePackArr.add("");
                        packLossArr.add(singlePackArr);
                        delayArr.add(singleDelayArr);
                        if ((beforeTime + (long) taskInfo.getInterval() * (j + 1)) == alarmData.getAlarmStartTime()) {
                            errorStart = i;
                        }
                        if ((beforeTime + (long) taskInfo.getInterval() * (j + 1)) == alarmData.getAlarmRecoveryTime()) {
                            errorEnd = i;
                        }
                        i++;
                    }
                }
            }
            beforeTime = rawData.getReportTime();
            JSONArray singlePackArr = new JSONArray();
            JSONArray singleDelayArr = new JSONArray();
            singleDelayArr.add(sdfMin.format(new Date(rawData.getReportTime() * 1000)));
            singlePackArr.add(sdfMin.format(new Date(rawData.getReportTime() * 1000)));
            singleDelayArr.add(rawData.getDelay() < 0 ? "" : rawData.getDelay());
            singlePackArr.add(rawData.getPackLoss() / 100);
            packLossArr.add(singlePackArr);
            delayArr.add(singleDelayArr);
            if (rawData.getReportTime() == alarmData.getAlarmStartTime()) {
                errorStart = i;
            }
            if (rawData.getReportTime() == alarmData.getAlarmRecoveryTime()) {
                errorEnd = i;
            }
            i++;
        }
        if (errorEnd == 0) {
            errorEnd = rawDataList.size();
        }
        errorEnd = Math.min(rawDataList.size() - 1, errorEnd);
//		if (errorStart == 0) {
//			errorStart = 1;
//		}
        String alarmType = localeMessage.getMessage("alarmList.interrupt");
        if (alarmData.getAlarmType() == AlarmTypeEnum.DELAY.getValue()) {
            alarmType = localeMessage.getMessage("alarmList.LatencyDegradation");
        } else if (alarmData.getAlarmType() == AlarmTypeEnum.PACKET_LOSS.getValue()) {
            alarmType = localeMessage.getMessage("alarmList.PLD");
        }
        String linkStr = alarmPreIp + "-" + alarmIp;
        Map<String, Object> replaceMap = new HashMap<>();
        replaceMap.put("${alarmType}", alarmType);
        replaceMap.put("${linkStr}", linkStr);
        replaceMap.put("${srcIp}", taskInfo.getSrcIp());
        replaceMap.put("${delayMax}", delayMax);
        if (taskInfo.getTaskType() == DataTypeEnum.DIAL.getValue()) {
            replaceMap.put("${topologyBox}", topoHtmlStr.toString());
            //查询流量
            TrendQuery q = new TrendQuery();
            q.setHigh(false);
            q.setEndTime(sdfMin.format(alarmData.getQueryEndTime() * 1000));
            q.setLevel(1);
//			Integer linkId = generateReportMapper.queryLinkId(alarmData.getRouteId(),alarmIp);
//			q.setLinkId(linkId != null ? linkId.toString() : "-1");
            q.setLinkId(alarmData.getRouteId().toString());
            q.setNodeIp(alarmIp);
            q.setPreNodeIp(taskInfo.getSrcIp());
            q.setQueryType(1);
            q.setSnmp(false);
            q.setSpecial(false);
            q.setStartTime(sdfMin.format(alarmData.getQueryStartTime() * 1000));
            VTrendEntity<List<Object>> entity = getDialDataTrend(q);
            if (entity.getLineOne() != null && entity.getLineOne().size() > 0) {
                JSONArray lineOne = new JSONArray();
                for (List<Object> strings : entity.getLineOne()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    lineOne.add(singleArr);
                }
                JSONArray lineTwo = new JSONArray();
                for (List<Object> strings : entity.getLineTwo()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    lineTwo.add(singleArr);
                }
                JSONArray inUseRateList = new JSONArray();
                JSONArray outUseRateList = new JSONArray();
                replaceMap.put("${inUseRateList}", inUseRateList);
                replaceMap.put("${outUseRateList}", outUseRateList);
                replaceMap.put("${lineOne}", lineOne);
                replaceMap.put("${lineTwo}", lineTwo);
                caseData.setType(1);
            }
        } else {
            replaceMap.put("${topologyBox}", "");
            //获取流量数据
            SimpleDateFormat sdf2 = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            TrendRequestQuery trendRequestQuery = new TrendRequestQuery();
            trendRequestQuery.setEndTime(sdf2.format(new Date(alarmData.getQueryEndTime() * 1000)));
            trendRequestQuery.setStartTime(sdf2.format(new Date(alarmData.getQueryStartTime() * 1000)));
            trendRequestQuery.setLinkId(alarmData.getRouteId().toString());
            trendRequestQuery.setOrgId(query.getOrgId());
            trendRequestQuery.setPreNodeIp(taskInfo.getSrcIp());
            trendRequestQuery.setNodeIp(taskInfo.getDestIp());
            trendRequestQuery.setQueryType(2);
            trendRequestQuery.setLevel(2);
            trendRequestQuery.setSnmp(alarmData.getTaskType() == DataTypeEnum.REPEAT.getValue());
            trendRequestQuery.setSpecial(alarmData.getTaskType() == DataTypeEnum.SPECIAL.getValue());
            VTrendEntity<List<String>> result = new VTrendEntity<>();
            if (trendRequestQuery.getSnmp()) {
                result = getDataTrend(trendRequestQuery);
            } else {
                trendRequestQuery.setSpecialId(taskInfo.getTaskId());
                result = getSpecialFlowTrend(trendRequestQuery);
            }
            JSONArray lineOne = new JSONArray();
            if (result.getLineOne() != null) {
                for (List<String> strings : result.getLineOne()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    lineOne.add(singleArr);
                }
            }
            JSONArray lineTwo = new JSONArray();
            if (result.getLineTwo() != null) {
                for (List<String> strings : result.getLineTwo()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    lineTwo.add(singleArr);
                }
            }
            JSONArray inUseRateList = new JSONArray();
            JSONArray outUseRateList = new JSONArray();
            if (taskInfo.getTaskType() == DataTypeEnum.SPECIAL.getValue()) {
                for (List<String> strings : result.getInUseRateList()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    inUseRateList.add(singleArr);
                }
                for (List<String> strings : result.getOutUseRateList()) {
                    JSONArray singleArr = new JSONArray();
                    singleArr.addAll(strings);
                    outUseRateList.add(singleArr);
                }
            }
            replaceMap.put("${inUseRateList}", inUseRateList);
            replaceMap.put("${outUseRateList}", outUseRateList);
            replaceMap.put("${lineOne}", lineOne);
            replaceMap.put("${lineTwo}", lineTwo);
        }
        replaceMap.put("${isRepeat}", alarmData.getTaskType() == DataTypeEnum.REPEAT.getValue() ? "2" : "");
        replaceMap.put("${packLossData}", delayArr.toString());
        replaceMap.put("${delayData}", packLossArr.toString());
        replaceMap.put("${destIp}", taskInfo.getDestIp());
        replaceMap.put("${destName}", taskInfo.getDestName());
        replaceMap.put("${alarmStartTime}", sdfMin.format(new Date(alarmData.getAlarmStartTime() * 1000)));
        replaceMap.put("${alarmEndTime}", sdfMin.format(new Date(alarmData.getAlarmRecoveryTime() * 1000)));
        replaceMap.put("${displayId}", alarmData.getDisplayId());
        replaceMap.put("${startIndex}", errorStart);
        replaceMap.put("${endIndex}", errorEnd);
        //写入图片
//        FileUtils.replaceFileStr(alarmListImagePath,targetPath,replaceMap);
        //复制所有的静态文件过去
        String path = templateSpecialPath;
        String fileName = "special";
        if (alarmData.getTaskType() == DataTypeEnum.DIAL.getValue()) {
            if (replaceMap.containsKey("${lineOne}")) {
                fileName = "alarmFlowList";
                path = templateAlarmFlowListPath;
            } else {
                fileName = "alarmList";
                path = templateAlarmListPath;
            }
        }
        File templateFile = new File(templatePath + "html" + File.separator + fileName);
        File targetFile = new File(targetPathStr + File.separator + targetName);
        FileUtils.copyAndReplaceFolder(templateFile, targetFile, replaceMap);
        String lan = LanguageUnits.getLocale().getLanguage();
        FileUtils.replaceFileStr(path + File.separator + "alarmList_" + lan + ".html", targetPath + "_" + lan + ".html", replaceMap);
        ImageUtils.generateImage(targetPath + "_" + lan + ".html", targetPath + ".jpg", targetPath + "cut.jpg", false, toolPath);
        return targetPath + ".jpg";
    }

    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(Integer routeId) {
        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(12);
        List<EngineLinkRouteResultPo> linkRoutePos = generateReportMapper.queryEngineLinkRouteResultDataByRouteId(routeId);
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return linkDeviceTypeMap;
        }

        // 链路linkId 和 设备ID 对应关系
        Map<String, Integer> linkRouteIpMap = new LinkedHashMap<>();
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            linkRouteIpMap.putIfAbsent(linkRoutePo.getIp(), linkRoutePo.getDevId());
        }

        List<Device> devices = generateReportMapper.findDevicesByIds(linkRouteIpMap.values().stream().distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return linkDeviceTypeMap;
        }


        Map<Integer, Integer> deviceDataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        for (Map.Entry<String, Integer> entry : linkRouteIpMap.entrySet()) {
            Integer deviceType = deviceDataCacheMap.get(entry.getValue());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(entry.getKey(), deviceType);
            }
        }

        return linkDeviceTypeMap;
    }

    /**
     * 处理其他扣分项
     *
     * @param alarmDataList
     * @param taskInfoMap
     */
    private void handleOther(List<AlarmData> alarmDataList, Map<String, TaskInfoData> taskInfoMap, AlarmTypeEnum alarmType) {
        //取出所有值
        for (AlarmData alarmData : alarmDataList) {
            TaskInfoData taskInfo = taskInfoMap.get(alarmData.getTaskId() + "_" + alarmData.getTaskType());
            /*
            最大值处理只有时延劣化
             */
            if (alarmType == AlarmTypeEnum.DELAY)
                handleWaveForm(alarmData, taskInfo);

        }
    }

    private void handleWaveForm(AlarmData alarmData, TaskInfoData taskInfo) {
        String tableName = DynamicTableContext.genTraceDataTableName(alarmData.getTaskId(), alarmData.getRouteId(), alarmData.getTaskType());
        List<RawData> rawDataList = generateReportClickMapper.getRawDataList(tableName, taskInfo.getDestIp(), alarmData.getRouteId(), alarmData.getQueryStartTime(), alarmData.getQueryEndTime());
        double otherTotal = 0;
        int otherCount = 0;
        double alarmTotal = 0;
        int alarmCount = 0;
        double maxDelay = -1;
        for (RawData rawData : rawDataList) {
            if (rawData.getDelay() > maxDelay) {
                maxDelay = rawData.getDelay();
            }
            if (rawData.getReportTime() < alarmData.getAlarmStartTime() || rawData.getReportTime() > alarmData.getAlarmRecoveryTime()) {
                otherTotal += rawData.getDelay();
                otherCount++;
            } else {
                alarmTotal += rawData.getDelay();
                alarmCount++;
            }
        }
        //计算平均值相差
        double otherAvg = 0, alarmAvg = 0;
        if (otherCount != 0) {
            otherAvg = otherTotal / otherCount;
        }
        if (alarmCount != 0) {
            alarmAvg = alarmTotal / alarmCount;
        }
        if (alarmAvg - otherAvg < 20) {
            alarmData.setScore(alarmData.getScore() - 15);
        }
        //写入最大值
        alarmData.setMaxDelay(maxDelay);
    }

    private void calRunTime(AlarmData alarmData) {
        //获取告警的运行时长
        long duration = alarmData.getAlarmRecoveryTime() - alarmData.getAlarmStartTime();
        if (duration < 600) {
            duration = 600;
        }
//        long startTime = alarmData.getAlarmStartTime() - (duration / 2);
//        long endTime = alarmData.getAlarmRecoveryTime() + (duration / 2);
        long startTime = alarmData.getAlarmStartTime() - (duration);
        long endTime = alarmData.getAlarmRecoveryTime() + (duration);
        alarmData.setQueryStartTime(startTime);
        alarmData.setQueryEndTime(endTime);
        List<AlarmRunTimeData> runTimeList = generateReportClickMapper.getRunTimeBy(alarmData.getRouteId(), startTime, endTime);
        if (runTimeList.size() == 0) {
            //没有数据直接0分处理
            alarmData.setScore(0);
            return;
        }
        if (runTimeList.size() < 15) {
            //数据数量小于15扣分5
            alarmData.setScore(alarmData.getScore() - 5);
        }
        Integer runTime = runTimeList.stream().filter(it -> it.getRunTime() != 0).collect(Collectors.toList()).get(0).getRunTime();
        //判断是否断续
        boolean b = false;
        Long afterReportTime = null;
        for (AlarmRunTimeData runTimeData : runTimeList) {
            if (afterReportTime == null) {
                afterReportTime = runTimeData.getReportTime();
            }
            if (afterReportTime.equals(runTimeData.getReportTime())) {
                continue;
            }
            Integer currentRunTime = Math.toIntExact(runTimeData.getReportTime() - afterReportTime);
            if (!currentRunTime.equals(runTime)) {
                b = true;
                break;
            }
        }
        //判断前后数据是否够
        if (!b) {
            int alarmCount = (int) runTimeList.stream().filter(it -> it.getAlarmId() != null && it.getAlarmId().equals(alarmData.getAlarmId())).count();
            int dataCount = alarmCount / 3;
            //数量/3就是前后的各占比数
            //前段数据的数量
            int beforeCount = (int) runTimeList.stream().filter(it -> it.getReportTime() < alarmData.getAlarmStartTime() && it.getReplenishFlag() == 0).count();
            int afterCount = (int) runTimeList.stream().filter(it -> it.getReportTime() > alarmData.getAlarmRecoveryTime() && it.getReplenishFlag() == 0).count();
            b = beforeCount < dataCount || afterCount < dataCount;
        }
        if (b) {
            //缺数据扣分40
            alarmData.setScore(alarmData.getScore() - 40);
        }
    }

    private List<WifiProblemData> getWifiProblemData(List<Integer> orgIds, GenerateReportQuery query) {
        // 所有的数据数据
        List<WifiCheckReportDetailsData> wifiDetailsList = getWifiAllInfo(orgIds, query);
        if (CollectionUtils.isEmpty(wifiDetailsList)) {
            return Collections.EMPTY_LIST;
        }
        // 上传
        int upErrorCount = 1;
        // 下载
        int downErrorCount = 2;
        // 信号强度
        int dbmErrorCount = 3;
        // 信号干扰
        int disturbErrorCount = 4;
        // 连接速率
        int linkSpeedErrorCount = 5;
        // 内网响应
        int latencyErrorCount = 6;
        // 加密协议
        int capabilitiesErrorCount = 7;
        Map<Integer, WifiProblemDataObject> problemDataMap = new HashMap<>(7);
        WifiReportRecordInfoResult infoResult = null;
        for (WifiCheckReportDetailsData detailsData : wifiDetailsList) {
            infoResult = new WifiReportRecordInfoResult(detailsData);
            WifiReportRecordInfo reportRecordErrorInfo = infoResult.getWifiReportRecordInfo();
            Integer mapKey = null;
            String remark = null, suggestion = null;
            //  信号强度(等级为差的数据进行统计数量)
            if (WifiReportUtils.existingProblems(reportRecordErrorInfo.getDbmLevel())) {
                mapKey = dbmErrorCount;
                remark = reportRecordErrorInfo.getDbmLevelQuestionExplain();
                suggestion = reportRecordErrorInfo.getDbmLevelQuestionRecommend();
                addDataMap(problemDataMap, localeMessage.getMessage("analysis.signalStrength"), mapKey, remark, suggestion);
            }
            //  信号干扰(等级为差的数据进行统计数量)
            if (WifiReportUtils.existingProblems(reportRecordErrorInfo.getDisturbLevel())) {
                mapKey = disturbErrorCount;
                remark = reportRecordErrorInfo.getDisturbLevelQuestionExplain();
                suggestion = reportRecordErrorInfo.getDisturbLevelQuestionRecommend();
                addDataMap(problemDataMap, localeMessage.getMessage("analysis.signalInterference"), mapKey, remark, suggestion);
            }
            //  连接速率(等级为差的数据进行统计数量)
            if (WifiReportUtils.existingProblems(reportRecordErrorInfo.getLinkSpeedLevel())) {
                mapKey = linkSpeedErrorCount;
                remark = reportRecordErrorInfo.getLinkSpeedLevelQuestionExplain();
                suggestion = reportRecordErrorInfo.getLinkSpeedLevelQuestionRecommend();
                addDataMap(problemDataMap, localeMessage.getMessage("analysis.connectionRate"), mapKey, remark, suggestion);
            }
            //  上传(等级为差的数据进行统计数量)
//            if (WifiReportUtils.existingProblems( reportRecordErrorInfo.getUpLevel())) {
//                mapKey = upErrorCount;
//                remark = reportRecordErrorInfo.getUpLevelQuestionExplain();
//                suggestion = reportRecordErrorInfo.getUpLevelQuestionRecommend();
//                addDataMap(problemDataMap, "上传速率", mapKey, remark, suggestion);
//            }
//            //  下载(等级为差的数据进行统计数量)
//            if (WifiReportUtils.existingProblems( reportRecordErrorInfo.getDownLevel())) {
//                mapKey = downErrorCount;
//                remark = reportRecordErrorInfo.getDownLevelQuestionExplain();
//                suggestion = reportRecordErrorInfo.getDownLevelQuestionRecommend();
//                addDataMap(problemDataMap, "下载速率", mapKey, remark, suggestion);
//            }
            //  内网响应(等级为差的数据进行统计数量)
            if (WifiReportUtils.existingProblems(reportRecordErrorInfo.getLatencyLevel())) {
                mapKey = latencyErrorCount;
                remark = reportRecordErrorInfo.getLatencyLevelQuestionExplain();
                suggestion = reportRecordErrorInfo.getLatencyLevelQuestionRecommend();
                addDataMap(problemDataMap, localeMessage.getMessage("analysis.IntranetResponse"), mapKey, remark, suggestion);
            }
            //  加密协议(等级为差的数据进行统计数量)
            if (WifiReportUtils.existingProblems(reportRecordErrorInfo.getCapabilitiesLevel())) {
                mapKey = capabilitiesErrorCount;
                remark = reportRecordErrorInfo.getCapabilitiesLevelQuestionExplain();
                suggestion = reportRecordErrorInfo.getCapabilitiesLevelQuestionRecommend();
                addDataMap(problemDataMap, localeMessage.getMessage("analysis.encryptionProtocol"), mapKey, remark, suggestion);
            }
        }


        int index = 0;
        List<WifiProblemData> result = Lists.newLinkedList();
        for (Map.Entry<Integer, WifiProblemDataObject> entry : problemDataMap.entrySet()) {
            index = index + 1;
            WifiProblemDataObject value = entry.getValue();
            WifiProblemData infoData = new WifiProblemData();
            infoData.setQualityCount(String.valueOf(value.getQualityCount()));
            infoData.setProblem(value.getName());
            infoData.setRemark(value.getRemark());
            infoData.setSuggestion(value.getSuggestion());
            infoData.setOrder(index);
            result.add(infoData);
        }
        return result;
    }

    private void addDataMap(Map<Integer, WifiProblemDataObject> problemDataMap, String name, Integer mapKey, String remark, String suggestion) {
        if (Objects.nonNull(mapKey)) {
            problemDataMap.putIfAbsent(mapKey, new WifiProblemDataObject(name, remark, suggestion));
            problemDataMap.get(mapKey).addQualityCount();
        }
    }

    /***
     * 查询wifi等级配置字段数据
     */
    private Map<String, String> getWifiUserExperience() {
        Map<String, String> result = new HashMap<>(12);
        List<DataTable> list = generateReportWifiMapper.getParamListByKey(SysDataTableParam.WIFI_EXPERIENCE_LEVEL_KEY);
        for (DataTable code : list) {
            result.put(code.getLable(), code.getValue());
        }
        return result;
    }

    /**
     * wifi质差top10
     *
     * @param orgIds
     * @return
     */
    private List<WifiTopData> getWifiTopData(List<Integer> orgIds, GenerateReportQuery query) {
        // TODO 郑兴泉
        List<WifiCheckReportDetailsData> wifiDetailsList = getWifiAllInfo(orgIds, query);
        if (CollectionUtils.isEmpty(wifiDetailsList)) {
            return Collections.EMPTY_LIST;
        }
        // 计算评分用于排序
        wifiDetailsList.forEach(detailsData -> {
            BigDecimal recordScore = WifiReportUtils.calculateRecordScore(detailsData.getDownAvgSpeed(), detailsData.getLatency());
            if (Objects.nonNull(recordScore)) {
                detailsData.setRecordScore(recordScore);
            } else {
                detailsData.setRecordScore(WifiReportUtils.ZERO);
            }
        });
        // 按照评分从小到大排序，只取前面10条数据
        wifiDetailsList.sort((o1, o2) -> {
            BigDecimal recordScore = o1.getRecordScore();
            BigDecimal recordScore2 = o2.getRecordScore();
            return recordScore.compareTo(recordScore2);
        });
        if (wifiDetailsList.size() > 10) {
            // 分段，不用 list.sub 方法
            List<List<WifiCheckReportDetailsData>> partition = Lists.partition(wifiDetailsList, 10);
            wifiDetailsList = partition.get(0);
        }
        int index = 1;
        List<WifiTopData> result = Lists.newLinkedList();
        // 所有的数据数据
        Map<String, String> userExperience = getWifiUserExperience();
        for (WifiCheckReportDetailsData detailsData : wifiDetailsList) {
            WifiTopData infoData = new WifiTopData();
            infoData.setOrder(index++);
            // 检测时间
            infoData.setCheckTime(DateUtil.timeStampToDateStr(detailsData.getStartTime(), DateUtil.YYYYMMDDHHMMSS));
            // 名称
            infoData.setName(detailsData.getName());
            // SSID
            infoData.setSSID(detailsData.getSsid());
            // 问题项统计
            infoData.setProblem(String.valueOf(WifiAnalysisParamCheck.statisticalQuestionItem(detailsData)));
            // 评分
            infoData.setOverallScore(detailsData.getRecordScore().toPlainString());
            // 等级
            String wifiReportLevel = WifiReportUtils.getWifiReportLevel(userExperience, detailsData.getRecordScore());
            wifiReportLevel = WifiReportUtils.getWifiReportLevelLanguage(wifiReportLevel);
            infoData.setOverallEva(wifiReportLevel);

            result.add(infoData);

        }
        return result;
    }

    /**
     * 计算出中继/专线复合质差
     *
     * @param repeatTopData
     * @return
     */
    private List<RepeatTaskCompoundTopData> filterRepeatCompoundData(List<ShowTopData> repeatTopData) {
        List<RepeatTaskCompoundTopData> resultList = new ArrayList<>();
        //复合质差目前先按照中断时长排序
        repeatTopData = repeatTopData.stream().filter(it -> it.getBrokenTime() > 0 || it.getPackTime() > 0).collect(Collectors.toList());
        repeatTopData.sort(Comparator.comparing(ShowTopData::getBrokenTime).reversed());
        int i = 0;
        while (resultList.size() < 10 && i < repeatTopData.size()) {
            ShowTopData data = repeatTopData.get(i);
            RepeatTaskCompoundTopData newData = new RepeatTaskCompoundTopData();
            newData.setOrder(i + 1);
            newData.setName(data.getDestName());
            newData.setSrcIp(data.getSrcIp());
            newData.setDestIp(data.getDestIp());
            newData.setUseRate(data.getUseRate());
            newData.setGoodRate(data.getGoodRate());
            newData.setBrokenCount(data.getBrokenCount());
            newData.setDegCount(data.getDelayCount() + data.getPackLossCount());
            resultList.add(newData);
            i++;
        }
        return resultList;
    }

    private List<RepeatTopData> filterRepeatData(List<ShowTopData> dialTopData, int type, List<Integer> dataIdList) {
        List<RepeatTopData> resultList = new ArrayList<>();
        //获取top10
        if (type == 0) {
            dialTopData = dialTopData.stream().filter(it -> it.getBrokenTime() > 0).sorted(Comparator.comparing(ShowTopData::getUseRateDouble)).collect(Collectors.toList());
        } else if (type == 1) {
            dialTopData = dialTopData.stream().filter(it -> it.getPackTime() > 0).sorted(Comparator.comparing(ShowTopData::getPackTime).reversed()).collect(Collectors.toList());
        } else if (type == 2) {
            dialTopData = dialTopData.stream().filter(it -> it.getDelayTime() > 0).sorted(Comparator.comparing(ShowTopData::getDelayTime).reversed()).collect(Collectors.toList());
        }
        int i = 0;
        while (resultList.size() < 10 && i < dialTopData.size()) {
            ShowTopData data = dialTopData.get(i);
            RepeatTopData newData = new RepeatTopData();
            newData.setOrder(i + 1);
            newData.setDestIp(data.getDestIp());
            newData.setName(data.getDestName());
            newData.setSrcIp(data.getSrcIp());
            newData.setRate(type == 0 ? data.getUseRate() : data.getGoodRate());
            newData.setAlarmCount(type == 0 ? data.getBrokenCount() : (data.getDelayCount() + data.getPackLossCount()));
            newData.setTime(type == 0 ? data.getBrokenTimeStr() : data.getDegTimeStr());
            resultList.add(newData);
            dataIdList.add(data.getTaskId());
            i++;
        }
        return resultList;
    }

    private OverViewData getOverview(DataTypeEnum dataType, GenerateReportQuery query, Integer totalCount, List<Integer> taskIds) {
        int brokenCount = taskIds.size() == 0 ? 0 : generateReportMapper.getAllAlarmCount(query, Collections.singletonList(AlarmTypeEnum.BREAK.getValue()), dataType.getValue(), taskIds);
        int degCount = taskIds.size() == 0 ? 0 : generateReportMapper.getAllAlarmCount(query, Arrays.asList(AlarmTypeEnum.PACKET_LOSS.getValue(), AlarmTypeEnum.DELAY.getValue()), dataType.getValue(), taskIds);
        int allCount = taskIds.size() == 0 ? 0 : generateReportMapper.getAllAlarmCount(query, Arrays.asList(AlarmTypeEnum.BREAK.getValue(), AlarmTypeEnum.PACKET_LOSS.getValue(), AlarmTypeEnum.DELAY.getValue()), dataType.getValue(), taskIds);
//        if (brokenCount == null) {
//            brokenCount = 0;
//        }
//        if (allCount == null) {
//            allCount = 0;
//        }
//        if (degCount == null) {
//            degCount = 0;
//        }
        int normalCount = totalCount - allCount;
        OverViewData data = new OverViewData();
        data.setBrokenCount(brokenCount);
        data.setDegCount(degCount);
        data.setNormalCount(normalCount);
        data.setTotalCount(totalCount);
        if (totalCount != 0) {
            data.setBrokenCountRate((double) (brokenCount * 10000 / totalCount) / 100);
            data.setDegCountRate((double) (degCount * 10000 / totalCount) / 100);
            data.setNormalCountRate((double) (normalCount * 10000 / totalCount) / 100);
        }
        return data;
    }

    /**
     * 计算复合质差top10
     *
     * @param dialTopData 全量数据
     * @return 按照复合质差排序后的数据
     */
    private List<DialTaskCompoundTopData> filterDialCompoundData(List<ShowTopData> dialTopData) {
        List<DialTaskCompoundTopData> resultList = new ArrayList<>();
        //复合质差目前先按照中断时长排序
        dialTopData.sort(Comparator.comparing(ShowTopData::getUseRateDouble));
        int i = 0;
        while (resultList.size() < 10 && i < dialTopData.size()) {
            ShowTopData data = dialTopData.get(i);
            DialTaskCompoundTopData newData = new DialTaskCompoundTopData();
            newData.setOrder(i + 1);
            newData.setDestIp(data.getDestIp());
            newData.setDestName(data.getDestName());
            newData.setUseRate(data.getUseRate());
            newData.setGoodRate(data.getGoodRate());
            newData.setBrokenCount(data.getBrokenCount());
            newData.setDegCount(data.getDelayCount() + data.getPackLossCount());
            resultList.add(newData);
            i++;
        }
        return resultList;
    }

    /**
     * 获取top10数据
     *
     * @param dialTopData 全量数据
     * @param type        0:中断，1:丢包劣化,2:时延劣化
     * @return 排序后的top10
     */
    private List<DialTaskTopData> filterDialData(List<ShowTopData> dialTopData, int type, List<Integer> dataIdList) {
        List<DialTaskTopData> resultList = new ArrayList<>();
        //获取top10
        if (type == 0) {
            dialTopData = dialTopData.stream().filter(it -> it.getBrokenTime() > 0).sorted(Comparator.comparing(ShowTopData::getUseRateDouble)).collect(Collectors.toList());
        } else if (type == 1) {
            dialTopData = dialTopData.stream().filter(it -> it.getPackTime() > 0).sorted(Comparator.comparing(ShowTopData::getPackTime).reversed()).collect(Collectors.toList());
        } else if (type == 2) {
            dialTopData = dialTopData.stream().filter(it -> it.getDelayTime() > 0).sorted(Comparator.comparing(ShowTopData::getDelayTime).reversed()).collect(Collectors.toList());
        }
        int i = 0;
        while (resultList.size() < 10 && i < dialTopData.size()) {
            ShowTopData data = dialTopData.get(i);
            DialTaskTopData newData = new DialTaskTopData();
            newData.setOrder(i + 1);
            newData.setDestIp(data.getDestIp());
            newData.setDestName(data.getDestName());
            newData.setRate(type == 0 ? data.getUseRate() : data.getGoodRate());
            int brokenCount = data.getBrokenCount();
            String timeStr = data.getBrokenTimeStr();
            if (type == 1) {
                brokenCount = data.getPackLossCount();
                timeStr = data.getPackTimeStr();
            } else if (type == 2) {
                brokenCount = data.getDelayCount();
                timeStr = data.getDelayTimeStr();
            }
            newData.setBrokenCount(brokenCount);
            newData.setTimeStr(timeStr);
            resultList.add(newData);
            dataIdList.add(data.getTaskId());
            i++;
        }
        return resultList;
    }


    private void calcQueryTime(GenerateReportQuery generateReportQuery) {
        //获取两天前的0点
        Calendar calendar = Calendar.getInstance();
        calendar.set(calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH), calendar.get(Calendar.DAY_OF_MONTH) - 2, 0, 0, 0);
        long tDaysTime = calendar.getTimeInMillis() / 1000;
        long oldStartTime = 0;
        long oldEndTime;
        long startTime = generateReportQuery.getStartTime();
        long endTime = generateReportQuery.getEndTime();
        boolean queryOld = startTime < tDaysTime;
        boolean queryNew = endTime > tDaysTime;
        if (queryOld) {
            oldStartTime = startTime;
        }
        if (endTime > tDaysTime && startTime < tDaysTime) {
            startTime = tDaysTime;
        }
        oldEndTime = Math.min(tDaysTime, endTime);
        generateReportQuery.setOldStartTime(oldStartTime);
        generateReportQuery.setOldEndTime(oldEndTime);
        generateReportQuery.setQueryOld(queryOld);
        generateReportQuery.setQueryNew(queryNew);
        generateReportQuery.setQueryEndTime(endTime);
        generateReportQuery.setQueryStartTime(startTime);
    }

    private List<ShowTopData> findTaskAnalysisTop(GenerateReportQuery query, Integer dataType, List<Integer> taskIdList) {
        List<TopData> topDataList = new ArrayList<>();
        if (query.isQueryNew()) {
            topDataList = generateReportClickMapper.getTopDataList(query, dataType, taskIdList);
        }
        if (query.isQueryOld()) {//组合数据,主要是把旧数据组合到最新数据中
            List<RunTimeDataPo> runTimeList = getRunTimeData(query, dataType, taskIdList);
            List<TopData> newList = new ArrayList<>(topDataList);
            Map<Integer, List<TopData>> infoMap = newList.stream().collect(Collectors.groupingBy(TopData::getDataId));
            for (RunTimeDataPo runTimeData : runTimeList) {
                Integer taskId = runTimeData.getDataId();
                if (!infoMap.containsKey(taskId)) {
                    TopData newInfo = new TopData();
                    newInfo.setDataId(taskId);
                    newInfo.setPackLossDuration(0);
                    newInfo.setDelayDuration(0);
                    newInfo.setBrokenDuration(0);
                    newInfo.setDegradationDuration(0);
                    infoMap.put(taskId, Collections.singletonList(newInfo));
                    topDataList.add(newInfo);
                }
                TopData info = infoMap.get(taskId).get(0);
                info.setBrokenDuration(info.getBrokenDuration() + runTimeData.getAlarmBrokenDuration().intValue());
                info.setDegradationDuration(info.getDegradationDuration() + runTimeData.getAlarmDegradationDuration().intValue());
                info.setPackLossDuration(info.getPackLossDuration() + runTimeData.getAlarmPackLossDuration().intValue());
                info.setDelayDuration(info.getDelayDuration() + runTimeData.getAlarmDelayDuration().intValue());
            }
        }
        List<Integer> idList = topDataList.stream().map(TopData::getDataId).collect(Collectors.toList());
        if (idList.size() == 0) {
            return new ArrayList<>();
        }
        //获取对应任务的配置信息
        List<ReportTaskData> taskDataList;
        if (dataType == DataTypeEnum.SPECIAL.getValue()) {
            taskDataList = generateReportMapper.getSpecialData(query, idList);
        } else if (dataType == DataTypeEnum.REPEAT.getValue()) {
            taskDataList = generateReportMapper.getRepeatData(query, idList);
        } else {
            taskDataList = generateReportMapper.getDialTaskData(query, idList);
        }
        Map<Integer, ReportTaskData> taskDataMap = new HashMap<>();
        for (ReportTaskData reportTaskData : taskDataList) {
            taskDataMap.put(reportTaskData.getDataId(), reportTaskData);
        }
        //计算次数
        List<AlarmCountData> brokenAlarmCountList, packAlarmCountList, delayAlarmCountList;
        brokenAlarmCountList = generateReportMapper.getAlarmCount(query, Collections.singletonList(1), idList, dataType);
        delayAlarmCountList = generateReportMapper.getAlarmCount(query, Collections.singletonList(2), idList, dataType);
        packAlarmCountList = generateReportMapper.getAlarmCount(query, Collections.singletonList(3), idList, dataType);
        Map<Integer, Integer> brokenAlarmCountMap = new HashMap<>(), packAlarmCountMap = new HashMap<>(), delayAlarmCountMap = new HashMap<>();
        for (AlarmCountData alarmCountData : brokenAlarmCountList) {
            brokenAlarmCountMap.put(alarmCountData.getTaskId(), alarmCountData.getAlarmCount());
        }
        for (AlarmCountData alarmCountData : delayAlarmCountList) {
            delayAlarmCountMap.put(alarmCountData.getTaskId(), alarmCountData.getAlarmCount());
        }
        for (AlarmCountData alarmCountData : packAlarmCountList) {
            packAlarmCountMap.put(alarmCountData.getTaskId(), alarmCountData.getAlarmCount());
        }
        //总的运行时长，用于计算可用率优良率
        List<RunTimeData> runTimeList = generateReportClickMapper.getRunTimeMap(query, dataType, idList);
        Map<Integer, Long> runTimeMap = new HashMap<>();
        for (RunTimeData alarmCountData : runTimeList) {
            runTimeMap.put(alarmCountData.getTaskId(), alarmCountData.getRunTime());
        }
        List<ShowTopData> showTopDataList = new ArrayList<>();
        //截取十条返回
//        topDataList = new ArrayList<>(topDataList.subList(0,10));
        for (int i = 0; i < topDataList.size(); i++) {
            TopData topData = topDataList.get(i);
            ReportTaskData taskData = taskDataMap.get(topData.getDataId());
            if (taskData == null) {
                continue;
            }
            Long runTime = runTimeMap.get(topData.getDataId());
            if (runTime == null || runTime == 0) {
                runTime = 1L;
            }
            long useRate = (runTime - topData.getBrokenDuration()) * 10000 / runTime;
            long goodRate = (runTime - topData.getDegradationDuration() - topData.getBrokenDuration()) * 10000 / runTime;
            ShowTopData data = new ShowTopData();
            data.setOrder(i + 1);
            if (useRate < 0) {
                useRate = 0L;
            }
            if (goodRate < 0) {
                goodRate = 0L;
            }
            data.setTaskId(topData.getDataId());
            data.setDestIp(taskData.getDestIp());
            data.setSrcIp(taskData.getSrcIp());
            data.setDestName(taskData.getDestName());
            data.setUseRate((double) useRate / 100 + "%");
            data.setGoodRate((double) goodRate / 100 + "%");
            data.setUseRateDouble((double) useRate / 100);
            data.setGoodRateDouble((double) goodRate / 100);
            data.setBrokenCount(brokenAlarmCountMap.get(topData.getDataId()));
            data.setPackLossCount(packAlarmCountMap.get(topData.getDataId()));
            data.setDelayCount(delayAlarmCountMap.get(topData.getDataId()));
            data.setBrokenTimeStr(calcTimeStr(topData.getBrokenDuration()));
            data.setDegTimeStr(calcTimeStr(topData.getDegradationDuration()));
            data.setPackTimeStr(calcTimeStr(topData.getPackLossDuration()));
            data.setDelayTimeStr(calcTimeStr(topData.getDelayDuration()));
            data.setDegTimeStr(calcTimeStr(topData.getDegradationDuration()));
            data.setBrokenTime(topData.getBrokenDuration());
            data.setDegTime(topData.getDegradationDuration());
            data.setPackTime(topData.getPackLossDuration());
            data.setDelayTime(topData.getDelayDuration());
            showTopDataList.add(data);
        }
        return showTopDataList;
    }

    private String calcTimeStr(Integer time) {
        String str = "";
        Integer dayTime = 60 * 60 * 24;
        if (time >= dayTime) {
            str += time / dayTime + localeMessage.getMessage("analysis.sky");
        }
        time = time % dayTime;
        dayTime = dayTime / 24;
        if (time >= dayTime) {
            str += time / dayTime + localeMessage.getMessage("analysis.hour");
        }
        time = time % dayTime;
        dayTime = dayTime / 60;
        if (time >= dayTime) {
            str += time / dayTime + localeMessage.getMessage("analysis.point");
        }
        time = time % dayTime;
        dayTime = dayTime / 60;
        if (time >= dayTime) {
            str += time / dayTime + localeMessage.getMessage("analysis.Second");
        }
        return str;
    }

    public VTrendEntity<List<String>> getDataTrend(TrendRequestQuery trendRequestQuery) {
        VTrendEntity<List<String>> trendEntity = new VTrendEntity<List<String>>();
        Long total = clickTrendAnalysisDao.getDataPointCount(trendRequestQuery);
        if (total == null || total == 0) {
            trendEntity.setLineOnetotal(0);
            trendEntity.setLineTwototal(0);
            return trendEntity;
        }
        List<VDataPointInfo> dataPointInfoList = clickTrendAnalysisDao.getDataPoints(trendRequestQuery);
        List<List<String>> inDataList = new ArrayList<>();
        List<List<String>> outDataList = new ArrayList<>();
        dataPointInfoList.forEach(dataPointInfo -> {
            String key = dataPointInfo.getKey();
            List<String> point = new ArrayList<>();
            point.clear();
            point.add(key);
            point.add(dataPointInfo.getInData() + "");
            inDataList.add(point);

            point = new ArrayList<>();
            point.add(key);
            point.add(dataPointInfo.getOutData() + "");
            outDataList.add(point);
        });
        trendEntity.setLineOnetotal(total);
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(total);
        trendEntity.setLineTwo(inDataList);
        return trendEntity;
    }


    public VTrendEntity<List<Object>> getDialDataTrend(TrendQuery trendQuery) {
        VTrendEntity<List<Object>> trendEntity = new VTrendEntity<>();

        List<Integer> linkIdList = trendQuery.getLinkIds();
        List<EngineRoute> engineRoutes = trendMapperDataDao.findEngineRouteByLinkIds(linkIdList);
        // 流量
        handleLevelTypeAndDuration(trendQuery, engineRoutes, BaseConstant.SNMP_FLOW);
        List<String> dataPoint = null;

        if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_MINUTE) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_MINUTE, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_HOUR, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_DAY) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_DAY, trendQuery.getLevelDuration());
        } else if (trendQuery.getLevelType() == TrendQuery.QUERY_LEVEL_TYPE_SECOND) {
            dataPoint = DateUtil.getDateTimeList(trendQuery.getStartTime(), trendQuery.getEndTime(), DateUtil.RATE_UNIT_SECOND, trendQuery.getLevelDuration());
        }

        Long total = 0L;
        trendEntity.setLineOnetotal(Long.valueOf(dataPoint.size()));
        trendEntity.setLineTwototal(Long.valueOf(dataPoint.size()));
        //转换成Map
        Map<String, VTrendDataPointInfo> dataPointMap = new LinkedHashMap<>();
        for (String time : dataPoint) {
            dataPointMap.put(time, new VTrendDataPointInfo(time, null, null));
        }
        //step 1  判断是否是专线
        String nodeIp = trendQuery.getNodeIp();
        String devIp = trendQuery.getDevIp();

        //专线没查到数据，再判断是否是中继 中继取本端，探针去当前节点s
        if (total == null || total == 0) {
            if (trendQuery.getSnmp()) {
                trendQuery.setInterfaceIp(trendQuery.getPreNodeIp());
                trendQuery.setDevIp(devIp);
            } else {
                trendQuery.setInterfaceIp(nodeIp);
                trendQuery.setDevIp(devIp);
            }
            total = clickTrendAnalysisDao.getDataPointCount2(trendQuery);
        }
        List<List<Object>> inDataList = new LinkedList<>();
        List<List<Object>> outDataList = new LinkedList<>();
        if (total == null || total == 0) {
            dataPointMap.forEach((time, pointInfo) -> {
                List<Object> point = new ArrayList<>();
                point.add(pointInfo.getKey());
                point.add("");
                inDataList.add(point);
                outDataList.add(point);
            });
            return trendEntity;
        }
        List<VTrendDataPointInfo> dataPointInfoList = clickTrendAnalysisDao.getDataPoints2(trendQuery);
        if (dataPointInfoList != null && dataPointInfoList.size() > 0) {
            for (VTrendDataPointInfo data : dataPointInfoList) {
                dataPointMap.put(data.getKey(), data);
            }
        } else {
            return null;
        }
        dataPointMap = sortTrendDataByKey(dataPointMap);//map根据时间排序
        dataPointMap.forEach((key, dataPointInfo) -> {
            List<Object> point = new LinkedList<>();
            point.clear();
            point.add(key);
            /*point.add(dataPointInfo.getInData() == null ? "" : dataPointInfo.getInData() + "");*/
            point.add(dataPointInfo.getInData() == null ? "" : dataPointInfo.getInData() < 0 ? "" : dataPointInfo.getInData() + "");
            inDataList.add(point);

            point = new ArrayList<>();
            point.add(key);
            /*point.add(dataPointInfo.getOutData() == null ? "" : dataPointInfo.getOutData() + "");*/
            point.add(dataPointInfo.getOutData() == null ? "" : dataPointInfo.getOutData() < 0 ? "" : dataPointInfo.getOutData() + "");
            outDataList.add(point);
        });
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwo(inDataList);
        // 获取设备信息，用于流量趋势图标题显示
        Integer orgId = trendQuery.getOrgId();
        List<String> devIds = new ArrayList<>();
        List<Integer> orgIds = new ArrayList<>();
        if (!trendQuery.getSnmp() && dataPointInfoList != null && dataPointInfoList.size() > 0) {
            devIds = dataPointInfoList.stream().filter(da -> StringUtils.isNotBlank(da.getDevIp())).map(da -> da.getDevIp()).distinct().collect(Collectors.toList());
            orgIds = dataPointInfoList.stream().filter(da -> null != da.getOrgId()).map(da -> da.getOrgId()).distinct().collect(Collectors.toList());
//            devIp = dataPointInfoList.get(0).getDevIp();
//            orgId = dataPointInfoList.get(0).getOrgId();
        }
        /*if (StringUtils.isNotBlank(devIp) && devIp.contains(".")) {
            devIp = String.valueOf(Ipv4Util.ipv4ToLong(devIp));
        }
        String devIpStr = null;
        if (StringUtils.isNotBlank(devIp)) {
            devIpStr = Ipv4Util.longToIpv4(Long.valueOf(devIp));
        }*/
        if (StringUtils.isNotBlank(devIp)) {
            devIds.add(devIp);
        }
        // TODO 先查询接口
//        Map<String, String> devInfo = trendMapper.getDevInfo(trendQuery.getNodeIp(), devIp, orgId);
        Map<String, String> devInfo = trendMapperDataDao.getDevInfo2(trendQuery.getNodeIp(), devIds, orgIds);
        /*if (CollectionUtils.isEmpty(devInfo)) {
            devInfo = trendMapper.getDevInfo(trendQuery.getNodeIp(), devIp, orgId);
        }*/
        if (devInfo != null && !devInfo.isEmpty()) {
            trendEntity.setDevName(devInfo.get("devName"));
            trendEntity.setInterfaceIp(devInfo.get("interfaceIp"));
            trendEntity.setInterfaceName(devInfo.get("interfaceName"));
        }
        return trendEntity;
    }

    private Map<String, VTrendDataPointInfo> sortTrendDataByKey(Map<String, VTrendDataPointInfo> map) {
        Object[] keys = map.keySet().toArray();
        Arrays.sort(keys);
        Map<String, VTrendDataPointInfo> sortMap = new LinkedHashMap<>();
        for (int i = 0; i < keys.length; i++) {
            sortMap.put(keys[i].toString(), map.get(keys[i]));
        }
        return sortMap;
    }

    public VTrendEntity<List<String>> getSpecialFlowTrend(TrendRequestQuery trendRequestQuery) {


        VTrendEntity<List<String>> trendEntity = new VTrendEntity<>();

        trendEntity.setLineOne(Lists.newLinkedList());
        trendEntity.setLineTwo(Lists.newLinkedList());


        SpecialMatchFlow specialMatchFlow = trendMapperDataDao.querySpecialMatchFlow(trendRequestQuery.getSpecialId());
        if (Objects.nonNull(specialMatchFlow)) {
            trendEntity.setMatchingType(specialMatchFlow.getMatchingType());
            trendRequestQuery.setDeviceId(specialMatchFlow.getDevId());
        }


        String startTime = trendRequestQuery.getStartTime();
        String endTime = trendRequestQuery.getEndTime();
        List<String> dateList = Lists.newLinkedList();

        // 查询流速信息
        trendRequestQuery.setQueryDataType(SNMP_FLOW);
        // 查询粒度
        handleLevelTypeAndDuration(trendRequestQuery);

        Integer levelDuration = trendRequestQuery.getLevelDuration();
        if (Objects.isNull(levelDuration)) {
            // 防止报错 ， 默认值处理
            levelDuration = 1;
            trendRequestQuery.setLevelDuration(1);
        }
        Integer level = trendRequestQuery.getLevel();
        // level: 4 秒 ，3 秒，2 分钟，1 小时，0 天
        if (Objects.isNull(level)) {
            level = TrendUtils.getNewLevelByQueryTimeAndTrendType(startTime, endTime, TrendUtils.DATA_TREND_TYPE, false).ordinal();
        }
        if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_DAY) {
            // 天
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_DAY, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_HOUR) {
            // 小时
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_HOUR, levelDuration);
        } else if (level == TrendRequestQuery.QUERY_LEVEL_TYPE_MINUTE) {
            // 分钟
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_MINUTE, levelDuration);
        } else {
            // 秒
            dateList = DateUtil.getDateTimeList(startTime, endTime, DateUtil.RATE_UNIT_SECOND, levelDuration);
        }

        List<VSpecialFlowVo> specialFlowTrend = clickTrendAnalysisDao.getSpecialFlowTrend(trendRequestQuery);
        if (CollectionUtils.isEmpty(specialFlowTrend)) {
            trendEntity.setLineOnetotal(0);
            trendEntity.setLineTwototal(0);
            return trendEntity;
        }

        Map<String, VSpecialFlowVo> specialFlowTrendCacheMap = specialFlowTrend.stream().collect(Collectors.toMap(VSpecialFlowVo::getKey, t -> t));
        List<VSpecialFlowVo> dataInfoList = new LinkedList<>();

        VSpecialFlowVo data = null;
        for (String time : dateList) {
            data = specialFlowTrendCacheMap.getOrDefault(time, null);
            if (Objects.isNull(data)) {
                data = new VSpecialFlowVo();
            }
            data.setKey(time);
            dataInfoList.add(data);
        }

        // 回收
        specialFlowTrendCacheMap.clear();
        specialFlowTrendCacheMap = null;

        List<List<String>> inDataList = Lists.newLinkedList();
        List<List<String>> outDataList = Lists.newLinkedList();
        List<List<String>> inUseRateList = Lists.newLinkedList();
        List<List<String>> outUseRateList = Lists.newLinkedList();
        dataInfoList.forEach(dataPointInfo -> {
            String key = dataPointInfo.getKey();
            List<String> point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getIntoSpeed()) ? "" : getValue(dataPointInfo.getIntoSpeed()));
            inDataList.add(point);

            point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getOutSpeed()) ? "" : getValue(dataPointInfo.getOutSpeed()));
            outDataList.add(point);

            //计算入利用率
            point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getIntoRate()) ? "" : getValue(dataPointInfo.getIntoRate()));
            inUseRateList.add(point);

            //计算出利用率
            point = Lists.newLinkedList();
            point.add(key);
            point.add(Objects.isNull(dataPointInfo.getOutRate()) ? "" : getValue(dataPointInfo.getOutRate()));
            outUseRateList.add(point);
        });
        trendEntity.setLineOnetotal(specialFlowTrend.size());
        trendEntity.setLineOne(outDataList);
        trendEntity.setLineTwototal(specialFlowTrend.size());
        trendEntity.setLineTwo(inDataList);
        trendEntity.setInUseRateList(inUseRateList);
        trendEntity.setOutUseRateList(outUseRateList);
        // 获取设备信息，用于流量趋势图标题显示
        String devIp = trendRequestQuery.getDevIp();
        Map<String, String> devInfo = trendMapperDataDao.getDevInfo(trendRequestQuery.getNodeIp(), devIp, trendRequestQuery.getOrgId());
        if (devInfo != null && !devInfo.isEmpty()) {
            trendEntity.setDevName(devInfo.get("devName"));
            trendEntity.setInterfaceIp(devInfo.get("interfaceIp"));
            trendEntity.setInterfaceName(devInfo.get("interfaceName"));
        }
        return trendEntity;
    }

    private String getValue(BigDecimal decimal) {
        return decimal.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private final String DEFAULT_LINK_ID = "-1";

    private void handleLevelTypeAndDuration(TrendQuery trendQuery, List<EngineRoute> engineRoutes, Integer type) {
        int level = trendQuery.getLevel();
        int dialInterval = 0;
        Integer taskDialInterval = null;
        List<Integer> bizDataIds = null;
        EngineRoute route = null;
        if (!CollectionUtils.isEmpty(engineRoutes)) {
            route = engineRoutes.get(0);
        }
        Integer dataSource = route.getDataSource();
        if (TrendQuery.QUERY_LEVEL_TYPE_SECOND == level) {
            if (Objects.nonNull(dataSource)) {
                // 拨测，
                if (DataSourceEnum.DIAL_TEST_PROBE.code() == dataSource || DataSourceEnum.HIGH_FREQUENCY.code() == dataSource) {
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                } else if (DataSourceEnum.BREAK_OFF_PROBE.code() == dataSource) {
                    // 中继（时延好流量需要单独查询粒度）
                    List<Integer> repeatBizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    taskDialInterval = getTaskDialInterval(type, repeatBizDataIds);
                } else {
                    // 专线数据
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                }
            }
        } else if (level == TrendQuery.QUERY_LEVEL_TYPE_HOUR) {
            // level == 2 主要是 处理 中继的流速的的粒度操作
            if (DataSourceEnum.BREAK_OFF_PROBE.code() == dataSource) {
                if (Objects.equals(type, BaseConstant.SNMP_FLOW)) {
                    // 中继（时延好流量需要单独查询粒度）
                    List<Integer> repeatBizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    taskDialInterval = getTaskDialInterval(type, repeatBizDataIds);
                }
            }
        }
        //找到最小颗粒度
        if (null != bizDataIds && bizDataIds.size() > 0) {
            taskDialInterval = trendMapperDataDao.getDialConfigMaxDialIntervalByIds(bizDataIds);
        }
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= 0) {
                trendQuery.setLevelType(4);
                trendQuery.setLevelDuration(taskDialInterval);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < BaseConstant.TASK_INTERVAL) {
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(dialInterval);
                } else {//其他颗粒度一个小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                }
            }
        } else {
            switch (level) {
                case 1://小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevelDuration(1);
                    break;
                case 2://分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
                default://默认分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevelDuration(1);
                    break;
            }
        }
    }

    private Integer getTaskDialInterval(Integer type, List<Integer> repeatBizDataIds) {
        Integer taskDialInterval = null;
        //  1 时延 ， 2 流速
        Integer queryDataType = type;
        if (Objects.isNull(type)) {
            queryDataType = BaseConstant.SNMP_DELAY;
        }
        if (null != repeatBizDataIds && repeatBizDataIds.size() > 0) {
            SpecialRepeatDialInterval repeatDialInterval = trendMapperDataDao.getRepeatDialInterval(repeatBizDataIds, queryDataType);
            if (Objects.nonNull(repeatDialInterval)) {
                taskDialInterval = repeatDialInterval.getDialInterval();
                if (null != taskDialInterval) {
                    if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), BaseConstant.SNMP_TASK_RATE_UNIT_MINUTE)) {
                        // 分钟
                        taskDialInterval = taskDialInterval.intValue() * BaseConstant.TASK_INTERVAL;
                    } else if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), BaseConstant.SNMP_TASK_RATE_UNIT_HOUR)) {
                        // 小时
                        taskDialInterval = taskDialInterval.intValue() * BaseConstant.TASK_INTERVAL * BaseConstant.TASK_INTERVAL;
                    }
                }
            }
        }

        return taskDialInterval;
    }

    /**
     * 处理分析对象颗粒度类型和时长
     *
     * @param trendQuery
     */
    private void handleLevelTypeAndDuration(TrendRequestQuery trendQuery) {

        int level = trendQuery.getLevel();
        int dialInterval = 0;
        Integer taskDialInterval = null;
        List<Integer> bizDataIds = null;
        // 如果是分钟和秒的粒度 ， 就查询 原始粒度
        if (TrendUtils.QUERY_LEVEL.MINUTE.ordinal() == trendQuery.getLevel() ||
                TrendUtils.QUERY_LEVEL.DETAIL_NORMAL.ordinal() == trendQuery.getLevel() ||
                TrendUtils.QUERY_LEVEL.DETAIL_HIGH.ordinal() == trendQuery.getLevel()) {


            List<EngineRoute> engineRoutes = null;
            if (!CollectionUtils.isEmpty(trendQuery.getLinkIds())) {
                engineRoutes = trendMapperDataDao.findEngineRouteByLinkIds(trendQuery.getLinkIds());
            } else {

                if (Objects.nonNull(trendQuery.getSpecialId())) {
                    engineRoutes = trendMapperDataDao.findEngineRouteBySpacialId(trendQuery.getSpecialId());
                }
            }

            EngineRoute route = null;
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                route = engineRoutes.get(0);
            }
            if (Objects.nonNull(route)) {
                Integer dataSource = route.getDataSource();
                Integer bizDataId = route.getBizDataId();
                // 专线要分开来查询
                if (dataSource == DataSourceEnum.SPECIAL_PROBE.code()) {
                    // 单独查询专线的数据 ， 看看是关联的 拨测还是中继的数据
                    SpecialData specialData = trendMapperDataDao.findSpacialData(bizDataId);
                    if (Objects.nonNull(specialData)) {
                        taskDialInterval = getTaskDialInterval(specialData, trendQuery);
                    } else {
                        bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                    }
                } else {
                    bizDataIds = engineRoutes.stream().map(er -> er.getBizDataId()).collect(Collectors.toList());
                }
            } else {
                if (Objects.equals(trendQuery.getLinkId(), DEFAULT_LINK_ID)) {
                    if (Objects.nonNull(trendQuery.getSpecialId())) {
                        // 单独查询专线的数据 ， 看看是关联的 拨测还是中继的数据
                        SpecialData specialData = trendMapperDataDao.findSpacialData(trendQuery.getSpecialId());
                        if (Objects.nonNull(specialData)) {
                            taskDialInterval = getTaskDialInterval(specialData, trendQuery);
                        }
                    }
                }
            }
            //找到最小颗粒度
            if (!CollectionUtils.isEmpty(bizDataIds)) {
                taskDialInterval = trendMapperDataDao.getDialConfigMaxDialIntervalByIds(bizDataIds);
            }
        }
        if (null != taskDialInterval) {
            dialInterval = taskDialInterval / BaseConstant.TASK_INTERVAL;
            //如果拨测频率小于一分钟则默认颗粒度1分钟
            if (dialInterval <= 0) {
                // 原始粒度
                trendQuery.setLevelType(4);
                trendQuery.setLevel(4);
                trendQuery.setLevelDuration(taskDialInterval);
            } else {
                //如果拨测频率小于一个小时颗粒度使用拨测频率得分钟
                if (dialInterval < FIGURE_60) {
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(dialInterval);
                } else {
                    //其他颗粒度一个小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevel(1);
                    trendQuery.setLevelDuration(1);
                }
            }
        } else {
            // level: 0 天,1 小时，2 分钟，3 秒(仅高频ping适用)，4 秒
            // levelType: 颗粒度类型，1分钟，2小时，3天,4秒
            switch (level) {
                case 1:
                    //小时
                    trendQuery.setLevelType(2);
                    trendQuery.setLevel(1);
                    trendQuery.setLevelDuration(1);
                    break;
                case 2:
                    //分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(1);
                    break;
                default:
                    //默认分钟
                    trendQuery.setLevelType(1);
                    trendQuery.setLevel(2);
                    trendQuery.setLevelDuration(1);
                    break;
            }
        }
    }

    private Integer getTaskDialInterval(SpecialData specialData, TrendRequestQuery trendQuery) {
        Integer taskDialInterval = null;
        // 匹配的中继信息
        // rateType ： 1 时延 ， 2 流速
        // 目前采集流速就只有分钟的粒度，所有直接算
        Integer queryDataType = trendQuery.getQueryDataType();
        if (Objects.isNull(queryDataType)) {
            queryDataType = BaseConstant.SNMP_DELAY;
        }
        if (Objects.nonNull(specialData)) {
            if (Objects.nonNull(specialData.getSnmpRepeatId())) {
                // 中继
                taskDialInterval = getSpecialTaskDialInterval(queryDataType, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
            } else if (Objects.nonNull(specialData.getDialConfigId())) {
                // 拨测
                if (Objects.equals(trendQuery.getQueryDataType(), SNMP_DELAY)) {
                    // // 时延
                    taskDialInterval = trendMapperDataDao.getDialConfigMaxDialIntervalByDialConfigIds(Lists.newArrayList(specialData.getDialConfigId()));
                } else if (Objects.equals(trendQuery.getQueryDataType(), SNMP_FLOW)) {
                    // 流量
                    taskDialInterval = getSpecialTaskDialInterval(SNMP_FLOW, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
                }
            } else {
                if (BaseConstant.SNMP_FLOW.equals(queryDataType)) {
                    // 流量数据
                    taskDialInterval = getSpecialTaskDialInterval(SNMP_FLOW, specialData.getSnmpRepeatId(), trendQuery.getDeviceId());
                }
            }
        }
        return taskDialInterval;
    }

    private Integer getSpecialTaskDialInterval(Integer queryDataType, Integer querySnmpRepeatId, Integer queryDeviceId) {
        Integer taskDialInterval = null;
        SpecialRepeatDialInterval repeatDialInterval = null;
        if (Objects.equals(queryDataType, SNMP_DELAY)) {
            // 时延
            repeatDialInterval = trendMapperDataDao.getRepeatDialInterval(Lists.newArrayList(querySnmpRepeatId), queryDataType);
        } else if (Objects.equals(queryDataType, SNMP_FLOW)) {
            // 流量
            repeatDialInterval = trendMapperDataDao.getFlowDialIntervalByDevId(Lists.newArrayList(queryDeviceId), queryDataType);
        }
        if (Objects.nonNull(repeatDialInterval)) {
            taskDialInterval = repeatDialInterval.getDialInterval();
            if (null != taskDialInterval) {
                if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_MINUTE)) {
                    // 分钟
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL;
                } else if (Objects.equals(repeatDialInterval.getDialIntervalUnit(), SNMP_TASK_RATE_UNIT_HOUR)) {
                    // 小时
                    taskDialInterval = taskDialInterval.intValue() * TASK_INTERVAL * TASK_INTERVAL;
                }
            }
        }
        return taskDialInterval;
    }
}
