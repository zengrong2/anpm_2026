package com.wdkj.plugs.alarm.list.service.impl;

import com.alibaba.excel.EasyExcel;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.google.common.collect.Sets;
import com.wdkj.plugs.alarm.list.dao.mysql.IFaultDao;
import com.wdkj.plugs.alarm.list.repository.handle.EngineAlarmServiceHandle;
import com.wdkj.plugs.alarm.list.service.EngineAlarmServer;
import com.wdkj.plugs.alarm.list.service.FaultService;
import com.wdkj.plugs.alarm.list.utils.EngineAlarmUtils;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.excel.MyWriteHandler;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.FaultLinkRouteQuery;
import com.wdkj.plugs.model.bo.MessagePromptQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmDeriveQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmEventQuery;
import com.wdkj.plugs.model.bo.device.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.to.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmCleanVo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.model.vo.alarm.EngineRouteAlarmCleanVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.model.vo.excel.ExportFaultLinkExport;
import com.wdkj.plugs.model.vo.excel.ExportLinkRouteExport;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.AbstractExcelExporter;
import com.wdkj.plugs.utils.excel.ExportEntity;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.topo.TopoNode;
import com.wdkj.plugs.utils.topo.TopoNodeUtil;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.util.IOUtils;
import org.apache.poi.xssf.usermodel.XSSFCellStyle;
import org.apache.poi.xssf.usermodel.XSSFFont;
import org.apache.poi.xssf.usermodel.XSSFRichTextString;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.alarm.list.utils.EngineAlarmUtils.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class FaultServiceImpl implements FaultService {
    protected static final Logger logger = LoggerFactory.getLogger(FaultServiceImpl.class);

    @Resource
    private IFaultDao faultMapper;

    @Resource
    private EngineAlarmServer engineAlarmServer;

    @Resource
    private TrendRestTemplateAware trendRestTemplateAware;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private InternationalizationControlService internationalizationControlService;

    @Resource
    private EngineAlarmServiceHandle engineAlarmServiceHandle;

    @Resource
    private FaultSpecialDataRestTemplateAware faultSpecialDataRestTemplateAware;

    @Override
    public PageList<Map<String, Object>> getFaultListForBigVersion(User user, FaultBigVersionQuery query, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 查询数据分页
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else {
                creatorId = user.getId();
            }
        }
        // 腾讯紧急告警ID集合，以逗号 "," 分隔
        String tencentIds = query.getTencentIds();
        if (StringUtils.isNotBlank(tencentIds)) {
            List<String> idList = Arrays.asList(tencentIds.split(",")).stream().filter(x -> StringUtils.isNotBlank(x))
                    .distinct().collect(Collectors.toList());
            if (idList.size() > FIGURE_2000) {
                idList = idList.subList(0, 2000);
            }
            query.setTencentIdList(idList);
            // 传了id代表查看详情，需去掉查询时间限制
            if (query != null && query.getInform() != null && query.getInform() == 1) {
                query.setStartTime(null);
                query.setEndTime(null);
            }
        }

        if (query.getCompareType() != null) {
            if (query.getCompareType() == TypeEnum.TYPE1.code()) {//小于等于60分钟
                query.setCompareTime(60 * 60);
            } else if (query.getCompareType() == TypeEnum.TYPE2.code()) {//大于60分钟
                query.setCompareTime(60 * 60);
            } else {
                // 分钟数
                if (query.getFaultStartTime() != null) {
                    query.setFaultStartTime(query.getFaultStartTime() * 60);
                }
                if (query.getFaultEndTime() != null) {
                    query.setFaultEndTime(query.getFaultEndTime() * 60);
                }
            }
        }
        //判断是否有分组条件，获取对应的任务id
        if (query.getGroupId() != null) {
            String proIds = null;
            String snmpIds = null;
            List<Integer> pros = faultMapper.getProByGroupId(query.getGroupId());
            if (!CollectionUtils.isEmpty(pros)) {
                for (int i = 0; i < pros.size(); i++) {
                    if (proIds == null) {
                        proIds = "," + pros.get(i) + ",";
                    } else {
                        proIds += "|," + pros.get(i) + ",";
                    }
                }
            } else {
                // 默认一个值 查询，防止 空值 报错
                proIds = ",-9999,";
            }

            List<Integer> snmps = faultMapper.getSnmpGroupId(query.getGroupId());
            if (!CollectionUtils.isEmpty(snmps)) {
                for (int i = 0; i < snmps.size(); i++) {
                    if (snmpIds == null) {
                        snmpIds = "," + snmps.get(i) + ",";
                    } else {
                        snmpIds += "|," + snmps.get(i) + ",";
                    }
                }
            } else {
                // 默认一个值 查询，防止 空值 报错
                snmpIds = ",-9999,";
            }
            query.setProIds(proIds);
            query.setSnmpIds(snmpIds);
        }
        // 处理未传参DelFlag，默认设置为查询正常
        if (query.getDelFlag() == null) {
            query.setDelFlag(0);
        }
        if (StringUtils.isNotEmpty(query.getFieldName())) {
            query.setFieldName("\"" + query.getFieldName() + "\"");
        }
        PageList<Map<String, Object>> pageList = faultMapper.getBigVersionForFaultList(creatorId, orgIds, query, pageBounds);


        setSnmpReatInfo(pageList);//根据故障清单dataSource=1的中继id查询devIp,srcIp,destIp并赋值,此方法是为了不关联snmp_repeat表，提高查询性能
        Date startTime, endTime;
        for (Map<String, Object> obj : pageList) {

            // 处理持续时间
            /*String faultEndTime = String.valueOf(obj.get("faultEndTime"));
            if (obj.get("faultStartTime") == null || "".equals(obj.get("faultStartTime")) || "null".equals(obj.get("faultStartTime"))) {
                endTime = LocalDateTime.parse(faultEndTime, timeFormatter);
            } else {
                endTime = LocalDateTime.now();
            }*/
            obj.putIfAbsent("faultEndTime", "");
            Object endTime1 = obj.get("faultEndTime");
            String faultEndTime = String.valueOf(endTime1);
            if (endTime1 != null && !"".equals(endTime1) && !"null".equals(endTime1)) {
                endTime = DateUtil.formatTime(faultEndTime, DateUtil.YYYYMMDDHHMMSS);
            } else {
                endTime = new Date();
            }
            /*endTime = StringUtils.isNotEmpty(faultEndTime)
                    ? LocalDateTime.parse(faultEndTime, timeFormatter)
                    : LocalDateTime.now();*/

            Object time = obj.get("faultStartTime");
            // 处理故障历时
            if (time == null || "".equals(time) || "null".equals(time)) {
                continue;
            }
            String faultStartTime = String.valueOf(time);
            startTime = DateUtil.formatTime(faultStartTime, DateUtil.YYYYMMDDHHMMSS);
            obj.put("dealDuration", DateUtil.getDatePoor(endTime, startTime));
        }

        return pageList;
    }


    //根据故障清单dataSource=1的中继id查询devIp,srcIp,destIp并赋值，此方法是为了不关联snmp_repeat表，提高查询性能
    @Deprecated
    public void setSnmpReatInfo(PageList<Map<String, Object>> pageList) {
        List<Integer> snmpRepeatIds = new LinkedList<>();
        for (Map<String, Object> obj : pageList) {
            String dataSource = String.valueOf(obj.get("dataSource"));
            if ("1".equals(dataSource)) {
                String bizDataId = String.valueOf(obj.get("bizDataId"));
                if (StringUtils.isNotEmpty(bizDataId)) {
                    String[] bizDataIds = bizDataId.split(",");
                    for (String snmpId : bizDataIds) {
                        snmpRepeatIds.add(Integer.parseInt(snmpId));
                    }
                }
            }
        }
        List<SnmpRepeat> list = new LinkedList<>();
        if (snmpRepeatIds.size() > 0) {
            list = faultMapper.getSnmpReatList(snmpRepeatIds);
        }

        if (list.size() > 0) {
            Map<String, SnmpRepeat> map = new HashMap<>(12);
            for (SnmpRepeat snmp : list) {
                map.put(snmp.getId().toString(), snmp);
            }
            for (Map<String, Object> obj : pageList) {
                String dataSource = String.valueOf(obj.get("dataSource"));
                if ("1".equals(dataSource)) {
                    String bizDataId = String.valueOf(obj.get("bizDataId"));
                    if (StringUtils.isNotEmpty(bizDataId)) {
                        String[] bizDataIds = bizDataId.split(",");
                        for (String snmpId : bizDataIds) {
                            SnmpRepeat snmpRepeat = map.get(snmpId);
                            if (snmpRepeat != null) {
                                obj.put("devIp", snmpRepeat.getDevIp());
                                obj.put("sourceIp", snmpRepeat.getSrcIp());
                                obj.put("destIp", snmpRepeat.getDestIp());
                                break;
                            }
                        }
                    }
                }
            }
        }

    }

    @Override
    public PageList<FaultDealRecordResult> getDealReportList(Integer reportId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 查询数据分页
        return faultMapper.getDealReportList(reportId, pageBounds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void shieldRecoverById(String ids, Integer type) {
        List<Integer> alarmIds = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(alarmIds)) {
            return;
        }
        engineAlarmServer.shieldRecoverById(alarmIds, type);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void routeShieldRecoverById(EngineRouteAlarmCleanVo alarmCleanVo) {
        List<Integer> engineAlarmCleanIdRoute = alarmCleanVo.getIds();
        if (CollectionUtils.isEmpty(engineAlarmCleanIdRoute)) {
            return;
        }
        engineAlarmServer.shieldRecoverRouteById(engineAlarmCleanIdRoute, alarmCleanVo.getType());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void shieldRecover(EngineAlarmCleanVo alarmCleanVo) {
        List<Integer> engineAlarmCleanIdAll = alarmCleanVo.getEngineAlarmCleanId(null);
        if (CollectionUtils.isEmpty(engineAlarmCleanIdAll)) {
            return;
        }
        List<Integer> engineAlarmCleanIdRoute = alarmCleanVo.getEngineAlarmCleanId(FaultTypeEnum.ROUTE_WAVE.code());
        if (!CollectionUtils.isEmpty(engineAlarmCleanIdRoute)) {
            engineAlarmServer.shieldRecoverRouteById(engineAlarmCleanIdRoute, alarmCleanVo.getType());
        }

        List<Integer> engineAlarmCleanId = engineAlarmCleanIdAll.stream().filter(id -> {
            return !engineAlarmCleanIdRoute.contains(id);
        }).collect(Collectors.toList());

        if (!CollectionUtils.isEmpty(engineAlarmCleanId)) {
            engineAlarmServer.shieldRecoverById(engineAlarmCleanId, alarmCleanVo.getType());
        }

    }

    @Override
    public ReportVoiceDefPo getVoiceDef(Integer userId) {
        return faultMapper.getVoiceDef(userId);
    }

    @Override
    public void saveOrupdateVoiceDef(ReportVoiceDefPo defPo) {
        defPo.setUpdateTime(DateUtil.formatTime(new Date()));
        if (defPo.getId() == null) {
            faultMapper.saveVoiceDef(defPo);
        } else {
            faultMapper.updateVoiceDef(defPo);
        }
    }

    @Override
    public Map<String, Object> getPrompt(Integer userId) {
        return faultMapper.getPrompt(userId);
    }

    @Override
    public void setPrompt(Integer userId, MessagePromptQuery prompt) {
        Map<String, Object> prompts = faultMapper.getPrompt(userId);

        if (prompts == null || prompts.size() == 0) {
            faultMapper.insertPrompt(userId, prompt);
        } else {
            faultMapper.updatePrompt(userId, prompt);
        }

    }

    @Override
    public AlarmBackVo getAlarmByReportId(Integer reportId) {
        return faultMapper.selectAlarmByPrimaryKeyByReportId(reportId);
    }

    public class FaultExcelExporter extends AbstractExcelExporter<EngineAlarmEventQuery, PageList<FaultLinkResult>> {

        FaultExcelExporter(EngineAlarmEventQuery query, HttpServletResponse response) {
            super(query, response);
        }

        @Override
        public EngineAlarmEventQuery prepareData(EngineAlarmEventQuery entity) {
            entity.setPageNo(1);
            entity.setPageSize(10000);
            return entity;
        }

        @Override
        public PageList<FaultLinkResult> queryData(EngineAlarmEventQuery query) {
            PageList<FaultLinkResult> faultLinkList = getFaultLinkList(query);
            faultLinkList.forEach(v -> v.setTaskId(query.getTaskId()));
            return faultLinkList;
        }

        @Override
        public List<? extends ExportEntity> afterData(PageList<FaultLinkResult> entity) {
            EngineAlarmEventQuery query = getQuery();
            Integer type = query.getTaskId();
            if (ObjectUtils.isEmpty(type)) {
                // 故障清单
                List<ExportFaultLinkExport> pageList = new ArrayList<>();
                for (FaultLinkResult faultLinkResult : entity) {
                    ExportFaultLinkExport exportFaultLinkResult = new ExportFaultLinkExport();
                    exportFaultLinkResult.setTriggerTime(faultLinkResult.getTriggerTime());
                    exportFaultLinkResult.setAssociatedLinkNum(faultLinkResult.getAssociatedLinkNum());
                    exportFaultLinkResult.setDestIp(faultLinkResult.getDestIp());
                    exportFaultLinkResult.setDestName(faultLinkResult.getDestName());
                    exportFaultLinkResult.setEndTime(faultLinkResult.getEndTime());
                    String recoveryType = faultLinkResult.getRecoveryType();
                    if ("0".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                    } else if ("1".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                    } else if ("2".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                    } else if ("3".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                    } else if ("4".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                    } else if ("5".equals(recoveryType)) {
                        exportFaultLinkResult.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                    }
                    exportFaultLinkResult.setSrcIp(faultLinkResult.getSrcIp());
                    exportFaultLinkResult.setTaskType(ConfigTypeEnum.lable(faultLinkResult.getTaskType()));
                    pageList.add(exportFaultLinkResult);
                }
                if (ObjectUtils.isEmpty(entity)) {
                    pageList.add(new ExportFaultLinkExport());
                }
                return pageList;
            } else {
                // 路径拓扑
                List<ExportLinkRouteExport> pageList = new ArrayList<>();
                for (FaultLinkResult faultLinkResult : entity) {
                    ExportLinkRouteExport exportLinkRouteExport = new ExportLinkRouteExport();
                    exportLinkRouteExport.setTriggerTime(faultLinkResult.getTriggerTime());
                    exportLinkRouteExport.setDurationOfTime(faultLinkResult.getDurationOfTime());
                    exportLinkRouteExport.setFaultIp(faultLinkResult.getDestIp());
                    exportLinkRouteExport.setStatus(faultLinkResult.getStatus() + "");
                    String status = faultLinkResult.getStatus() + "";
                    if ("1".equals(status)) {
                        exportLinkRouteExport.setStatus(ExportEnum.EXCEL_UNRECOVERED.lable());
                    } else if ("0".equals(status)) {
                        exportLinkRouteExport.setStatus((ExportEnum.EXCEL_RECOVER.lable()));
                    } else {
                        exportLinkRouteExport.setStatus("");
                    }
                    Integer alarmType = faultLinkResult.getAlarmType();
                    if (alarmType == 1) {
                        exportLinkRouteExport.setAlarmType(ExportEnum.EXCEL_INTERRUPT.lable());
                    } else if (alarmType == 2) {
                        exportLinkRouteExport.setAlarmType(ExportEnum.EXCEL_DEGRADATION.lable());
                    } else if (alarmType == 3) {
                        exportLinkRouteExport.setAlarmType(ExportEnum.EXCEL_LOSS.lable());
                    } else {
                        exportLinkRouteExport.setAlarmType("");
                    }
                    String recoveryType = faultLinkResult.getRecoveryType();
                    if ("0".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_UPGRADE.lable());
                    } else if ("1".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_DOWN.lable());
                    } else if ("2".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_SWITCHING.lable());
                    } else if ("3".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_RECOVERY.lable());
                    } else if ("4".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_OTHER.lable());
                    } else if ("5".equals(recoveryType)) {
                        exportLinkRouteExport.setRecoveryType(ExportEnum.EXCEL_FAILED_LINK_RECOVERY.lable());
                    }
                    exportLinkRouteExport.setFaultIp(faultLinkResult.getFaultIp());
                    exportLinkRouteExport.setTaskType(ConfigTypeEnum.lable(faultLinkResult.getTaskType()));
                    pageList.add(exportLinkRouteExport);
                }
                if (ObjectUtils.isEmpty(entity)) {
                    pageList.add(new ExportLinkRouteExport());
                }
                return pageList;
            }

        }

        @Override
        public void writeToFile(List<? extends ExportEntity> entity, HttpServletResponse response) throws IOException {
            // 使用EasyExcel生成Excel文件并将其写入到输出流
            if (entity.get(0) instanceof ExportFaultLinkExport) {
                EasyExcel.write(response.getOutputStream(), ExportFaultLinkExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
            } else if (entity.get(0) instanceof ExportLinkRouteExport) {
                EasyExcel.write(response.getOutputStream(), ExportLinkRouteExport.class)
                        .registerWriteHandler(new MyWriteHandler(localeMessage)).sheet("Sheet 1").doWrite(entity);
            }
        }


    }

    @Override
    public void exportFaultLinkList(EngineAlarmEventQuery query, HttpServletResponse response) throws IOException {
        FaultExcelExporter faultExcelExporter = new FaultExcelExporter(query, response);
        faultExcelExporter.export();
    }

    @Override
    public PageList<FaultLinkResult> getFaultLinkList(EngineAlarmEventQuery query) {


        // 主要兼容路径拓扑的显示
        if (!CollectionUtils.isEmpty(query.getReportIds())) {
            return getBatchFaultLinkList(query);
        }

        Integer reportId = query.getReportId();
        Integer taskId = query.getTaskId();
        Integer pageNo = query.getPageNo();
        Integer pageSize = query.getPageSize();
        if (Objects.isNull(reportId) && Objects.isNull(taskId)) {
            logger.info("告警ID和taskId不能同时为空");
            return new PageList<>(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }

        ProbeSysDialTaskDestIpNamePo config = null;
        EngineAlarmPO alarmPO = null;
        // 这个 taskId 是路径拓扑 在使用
        if (Objects.nonNull(taskId)) {
            config = engineAlarmServer.getSysDialConfigTaskByTaskId(taskId);
            alarmPO = engineAlarmServer.selectDataById(reportId);
        }
        // 这个变量主要是故障清单使用，防止有多个导致的问题
        List<Integer> bizDataIds = Lists.newLinkedList();
        if (StringUtils.isNotBlank(query.getBizDataId())) {
            bizDataIds = ListUtils.StringToList(query.getBizDataId());
        } else {
            if (Objects.nonNull(taskId)) {
                bizDataIds.add(taskId);
            }
        }
        // 是 getRecoveryed 数据状态，恢复与未恢复
        List<Integer> eventIds = engineAlarmServer.queryEventIdsByAlarmId(reportId, bizDataIds, null);
        if (CollectionUtils.isEmpty(eventIds)) {
            return new PageList<>(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<FaultLinkResult> list = faultMapper.getFaultLinkList(reportId, eventIds, pageBounds);
        if (list.size() > 0) {

            Map<Integer, ProbeSysDialTaskDestIpNamePo> probeSysDialTaskDestIpNameCacheMap =
                    queryTaskDestIpName(list.stream().map(FaultLinkResult::getBizDataId).collect(Collectors.toSet()),
                            query.getOrgIds());
            // 查询故障节点
            TencentReport tencentReport = engineAlarmServer.selectTencentReportById(reportId);
            if (Objects.isNull(tencentReport)) {
                tencentReport = new TencentReport();
            }
            // 故障IP地址
            String faultIp = StringUtils.EMPTY;
            if (StringUtils.isNotBlank(tencentReport.getErrorIps())) {
                faultIp = tencentReport.getErrorIps();
            }
            // 最远可达或链路切换
            final boolean isMaximumReach = StringUtils.isNotBlank(tencentReport.getErrorIpsDetail())
                    && tencentReport.getErrorIpsDetail().contains(localeMessage.getMessage("alarmList.TheFurthestReachable"));


            // 单独查询 拨测任务类型
            List<Integer> taskIds = list.stream().filter(faultLinkResult -> {
                return TypeEnum.TYPE0.code() == faultLinkResult.getDataSource() ||
                        TypeEnum.TYPE4.code() == faultLinkResult.getDataSource();
            }).map(FaultLinkResult::getBizDataId).collect(Collectors.toList());

            List<ProbeSysDialTaskConfigTypePo> dialTaskConfigTypePos = Lists.newArrayList();
            if (!CollectionUtils.isEmpty(taskIds)) {
                dialTaskConfigTypePos = engineAlarmServer.querySysDialTaskConfigTypeByTaskId(taskIds);
            }


            for (FaultLinkResult faultLink : list) {
                faultLink.setAssociatedLinkNum(faultLink.getDisplayId());
                faultLink.setFaultIp(faultIp);
                // 最远可达
                faultLink.setExtraFlag(isMaximumReach ? 1 : 0);

                if (Objects.nonNull(config)) {
                    faultLink.setTaskDestIp(config.getDestIp());
                    faultLink.setTaskDestIpName(config.getDestIpName());
                    faultLink.setGetherIp(config.getGetherIp());
                    faultLink.setGetherName(config.getGetherName());
                }
                ProbeSysDialTaskDestIpNamePo probeSysDialTaskDestIpNamePo = probeSysDialTaskDestIpNameCacheMap.get(faultLink.getBizDataId());
                if (Objects.nonNull(probeSysDialTaskDestIpNamePo)) {
                    faultLink.setDestName(probeSysDialTaskDestIpNamePo.getDestIpName());
                }
                //
                ProbeSysDialTaskConfigTypePo taskConfigTypePo = dialTaskConfigTypePos.stream().filter(probeSysDialTaskConfigTypePo -> {
                    return Objects.equals(faultLink.getBizDataId(), probeSysDialTaskConfigTypePo.getId());
                }).findFirst().orElse(null);
                if (taskConfigTypePo != null) {
                    faultLink.setTaskType(taskConfigTypePo.getConfigType());
                    faultLink.setConfigType(taskConfigTypePo.getConfigType());
                }

                if (Objects.nonNull(alarmPO)) {

                    faultLink.setStatus(alarmPO.getRecoveryed());
                    faultLink.setAlarmCauseType(alarmPO.getAlarmCauseType());
                    faultLink.setAlarmType(alarmPO.getAlarmType());


                    // 处理故障历时
                    if (StringUtils.isNotBlank(faultLink.getTriggerTime())) {
                        Date startTime = DateUtil.formatTime(faultLink.getTriggerTime(), DateUtil.YYYYMMDDHHMMSS);
                        Date alarmEndTime;
                        String faultEndTime = faultLink.getEndTime();
                        if (StringUtils.isNotBlank(faultEndTime)) {
                            alarmEndTime = DateUtil.formatTime(faultEndTime, DateUtil.YYYYMMDDHHMMSS);
                        } else {
                            alarmEndTime = new Date();
                        }
                        faultLink.setDurationOfTime(DateUtil.getDatePoor(alarmEndTime, startTime));
                    }
                }
            }
        }

        return list;
    }

    private Map<Integer, ProbeSysDialTaskDestIpNamePo> queryTaskDestIpName(Set<Integer> taskIds, List<Integer> orgIdList) {
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_MAP;
        }

        DestIpDeviceNameQuery nameQuery = new DestIpDeviceNameQuery();
        nameQuery.setTaskIds(Lists.newArrayList(taskIds));
        nameQuery.setOrgIds(orgIdList);
        List<NodeIpDeviceName> destIpNamePos = trendRestTemplateAware.queryTaskDestIpName(nameQuery);
        if (CollectionUtils.isEmpty(destIpNamePos)) {
            return Collections.EMPTY_MAP;
        }
        Map<Integer, ProbeSysDialTaskDestIpNamePo> dataMap = new HashMap<>();
        for (NodeIpDeviceName destIpNamePo : destIpNamePos) {
            ProbeSysDialTaskDestIpNamePo probeSysDialTaskDestIpNamePo = new ProbeSysDialTaskDestIpNamePo();
            probeSysDialTaskDestIpNamePo.setTaskName(destIpNamePo.getDeviceName());
            probeSysDialTaskDestIpNamePo.setId(destIpNamePo.getTaskId());
            probeSysDialTaskDestIpNamePo.setDestIpName(destIpNamePo.getDeviceName());
            dataMap.put(destIpNamePo.getTaskId(), probeSysDialTaskDestIpNamePo);
        }
        return dataMap;
    }


    @Override
    public PageList<FaultLinkResult> getBatchFaultLinkList(EngineAlarmEventQuery query) {

        List<Integer> reportIds = query.getReportIds();
        Integer reportId = null;
        Integer taskId = query.getTaskId();
        Integer pageNo = query.getPageNo();
        Integer pageSize = query.getPageSize();
        if (CollectionUtils.isEmpty(reportIds) && Objects.isNull(taskId)) {
            logger.info("告警ID和taskId不能同时为空");
            return new PageList<>(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }

        ProbeSysDialTaskDestIpNamePo config = null;
        // 这个 taskId 是路径拓扑 在使用
        if (Objects.nonNull(taskId)) {
            config = engineAlarmServer.getSysDialConfigTaskByTaskId(taskId);
        }
        // 查询故障节点
        List<Integer> eventIds = new ArrayList<>(reportIds.size());
        Map<String, TencentReportObject> dataMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(reportIds)) {
            // 查询故障节点
            List<TencentReport> alarmPOs = engineAlarmServer.selectEngineAlarmDeriveByAlarmId(reportIds, Lists.newArrayList(taskId));
            for (TencentReport tencentReport : alarmPOs) {
                if (StringUtils.isBlank(tencentReport.getEventIds())) {
                    continue;
                }
                List<Integer> eventIdAll = ListUtils.StringToList(tencentReport.getEventIds());
                eventIds.addAll(eventIdAll);

                for (Integer eventId : eventIdAll) {
                    TencentReportObject tencentReportObject = new TencentReportObject();
                    tencentReportObject.setReportId(tencentReport.getAlarmId());
                    tencentReportObject.setErrorIps(tencentReport.getErrorIps());
                    tencentReportObject.setErrorIpsDetail(tencentReport.getErrorIpsDetail());
                    tencentReportObject.setRecoveryTime(tencentReport.getCbaRecoveryTime());
                    tencentReportObject.setAlarmType(tencentReport.getAlarmType());
                    tencentReportObject.setRecoveryed(tencentReport.getRecoveryed());
                    tencentReportObject.setAlarmCauseType(tencentReport.getAlarmCauseType());
                    dataMap.put(String.valueOf(eventId), tencentReportObject);
                }
            }
        }
        if (CollectionUtils.isEmpty(eventIds)) {
            return new PageList<>(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0));
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<FaultLinkResult> list = faultMapper.getFaultLinkList(reportId, eventIds, pageBounds);
        if (list.size() > 0) {

            Map<Integer, ProbeSysDialTaskDestIpNamePo> probeSysDialTaskDestIpNameCacheMap =
                    queryTaskDestIpName(list.stream().map(FaultLinkResult::getBizDataId).collect(Collectors.toSet()),
                            query.getOrgIds());
//            if (probeSysDialTaskDestIpNameCacheMap.isEmpty()) {
//                // 查询目标名称
//                List<ProbeSysDialTaskDestIpNamePo> destIpNameByDestIpAll = engineAlarmServer.querySysDialTaskDestIpNameByTaskId(list.stream().map(FaultLinkResult::getBizDataId).collect(Collectors.toSet()));
//                if (!CollectionUtils.isEmpty(destIpNameByDestIpAll)) {
//                    probeSysDialTaskDestIpNameCacheMap = destIpNameByDestIpAll.stream().collect(Collectors.toMap(ProbeSysDialTaskDestIpNamePo::getId, t -> t));
//                }
//            }

            // 单独查询 拨测任务类型
            List<Integer> taskIds = list.stream().filter(faultLinkResult -> {
                return TypeEnum.TYPE0.code() == faultLinkResult.getDataSource() ||
                        TypeEnum.TYPE4.code() == faultLinkResult.getDataSource();
            }).map(FaultLinkResult::getBizDataId).collect(Collectors.toList());

            List<ProbeSysDialTaskConfigTypePo> dialTaskConfigTypePos = Lists.newArrayList();
            if (!CollectionUtils.isEmpty(taskIds)) {
                dialTaskConfigTypePos = engineAlarmServer.querySysDialTaskConfigTypeByTaskId(taskIds);
            }

            String message = localeMessage.getMessage("alarmList.TheFurthestReachable");
            Date alarmEndTimeTemplate = new Date();
            for (FaultLinkResult faultLink : list) {
                faultLink.setAssociatedLinkNum(faultLink.getDisplayId());


                //
                ProbeSysDialTaskConfigTypePo taskConfigTypePo = dialTaskConfigTypePos.stream().filter(probeSysDialTaskConfigTypePo -> {
                    return Objects.equals(faultLink.getBizDataId(), probeSysDialTaskConfigTypePo.getId());
                }).findFirst().orElse(null);
                if (taskConfigTypePo != null) {
                    faultLink.setTaskType(taskConfigTypePo.getConfigType());
                    faultLink.setConfigType(taskConfigTypePo.getConfigType());
                }

                TencentReportObject reportObject = dataMap.get(faultLink.getEventId());
                if (reportObject != null) {

                    // 告警ID
                    faultLink.setAlarmId(reportObject.getReportId());
                    // 故障IP地址
                    faultLink.setFaultIp(StringUtils.defaultString(reportObject.getErrorIps(), StringUtils.EMPTY));
                    faultLink.setStatus(reportObject.getRecoveryed());
                    faultLink.setAlarmCauseType(reportObject.getAlarmCauseType());
                    faultLink.setAlarmType(reportObject.getAlarmType());

                    // 最远可达或链路切换
                    boolean isMaximumReach = StringUtils.isNotBlank(reportObject.getErrorIpsDetail())
                            && reportObject.getErrorIpsDetail().contains(message);
                    // 最远可达
                    faultLink.setExtraFlag(isMaximumReach ? 1 : 0);
                }

                if (Objects.nonNull(config)) {
                    faultLink.setTaskDestIp(config.getDestIp());
                    faultLink.setTaskDestIpName(config.getDestIpName());
                    faultLink.setGetherIp(config.getGetherIp());
                    faultLink.setGetherName(config.getGetherName());
                }
                ProbeSysDialTaskDestIpNamePo probeSysDialTaskDestIpNamePo = probeSysDialTaskDestIpNameCacheMap.get(faultLink.getBizDataId());
                if (Objects.nonNull(probeSysDialTaskDestIpNamePo)) {
                    faultLink.setDestName(probeSysDialTaskDestIpNamePo.getDestIpName());
                }

                // 处理故障历时
                if (StringUtils.isNotBlank(faultLink.getTriggerTime())) {
                    Date startTime = DateUtil.formatTime(faultLink.getTriggerTime(), DateUtil.YYYYMMDDHHMMSS);
                    Date alarmEndTime;
                    String faultEndTime = faultLink.getEndTime();
                    if (StringUtils.isNotBlank(faultEndTime)) {
                        alarmEndTime = DateUtil.formatTime(faultEndTime, DateUtil.YYYYMMDDHHMMSS);
                    } else {
                        alarmEndTime = alarmEndTimeTemplate;
                    }
                    faultLink.setDurationOfTime(DateUtil.getDatePoor(alarmEndTime, startTime));
                }
            }
        }

        return list;
    }

    static class TencentReportObject {
        private Integer reportId;
        private String recoveryTime;
        private String errorIps;
        private String errorIpsDetail;
        private Integer recoveryed;
        private Integer alarmCauseType;
        private Integer alarmType;

        public Integer getRecoveryed() {
            return recoveryed;
        }

        public void setRecoveryed(Integer recoveryed) {
            this.recoveryed = recoveryed;
        }

        public Integer getAlarmCauseType() {
            return alarmCauseType;
        }

        public void setAlarmCauseType(Integer alarmCauseType) {
            this.alarmCauseType = alarmCauseType;
        }

        public Integer getAlarmType() {
            return alarmType;
        }

        public void setAlarmType(Integer alarmType) {
            this.alarmType = alarmType;
        }

        public Integer getReportId() {
            return reportId;
        }

        public void setReportId(Integer reportId) {
            this.reportId = reportId;
        }

        public String getRecoveryTime() {
            return recoveryTime;
        }

        public void setRecoveryTime(String recoveryTime) {
            this.recoveryTime = recoveryTime;
        }

        public String getErrorIps() {
            return errorIps;
        }

        public void setErrorIps(String errorIps) {
            this.errorIps = errorIps;
        }

        public String getErrorIpsDetail() {
            return errorIpsDetail;
        }

        public void setErrorIpsDetail(String errorIpsDetail) {
            this.errorIpsDetail = errorIpsDetail;
        }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Override
    public Map<Integer, List<FaultLinkResult>> getFaultLinkListByIds(String reportIds) {
        if (StringUtils.isBlank(reportIds)) {
            return Collections.EMPTY_MAP;
        }
        HashMap map = new HashMap(12);
        List<Integer> idList = ListUtils.StringToList(reportIds);
        List<Integer> eventIds = null;
        DateTimeFormatter pattern = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        List<Integer> bizDataIds = Lists.newLinkedList();
        for (Integer reportId : idList) {
            eventIds = engineAlarmServer.queryEventIdsByAlarmId(reportId, bizDataIds, null);
            List<FaultLinkResult> list = faultMapper.getFaultLinkListByIds(reportId, eventIds);
            if (list.size() > 0) {
                // 查询故障节点
                TencentReport tencentReport = engineAlarmServer.selectTencentReportById(reportId);
                // 获取故障恢复时间
                String recoveryTime = tencentReport.getCbaRecoveryTime();
                LocalDateTime reportRecoveryTime = null;

                if (StringUtils.isNotBlank(recoveryTime)) {
                    reportRecoveryTime = LocalDateTime.parse(recoveryTime, pattern);
                }
                // 查询影响链路最近一次事件的恢复时间
                Map<String, FaultLinkResult> recoveryLinks = faultMapper.getRecentEventRecoveryTimeList(eventIds)
                        .stream()
                        .collect(Collectors.toMap(x -> x.getEventId(), x -> x));
                // 是否所有受影响的链路事件都恢复了
                // 判断依据：恢复数据总数 大于或等于（>=）总数量
                boolean isAllRecovery = recoveryLinks.size() >= list.size();
                // 故障IP地址
                String faultIp = StringUtils.EMPTY;
                String errorIps = tencentReport.getErrorIps();
                if (StringUtils.isNotBlank(errorIps) && errorIps.contains(",")) {
                    faultIp = errorIps.split(",", 2)[0];
                }
                // 最远可达或链路切换
                final boolean isMaximumReach = StringUtils.isNotBlank(tencentReport.getErrorIpsDetail())
                        && tencentReport.getErrorIpsDetail().contains(localeMessage.getMessage("alarmList.TheFurthestReachable"));
                FaultLinkResult recoveryLink;
                LocalDateTime endTime;
                for (FaultLinkResult faultLink : list) {
                    faultLink.setAssociatedLinkNum(faultLink.getDisplayId());
                    faultLink.setFaultIp(faultIp);
                    // 最远可达
                    faultLink.setExtraFlag(isMaximumReach ? 1 : 0);
                    if (recoveryLinks.containsKey(faultLink.getEventId())) {
                        recoveryLink = recoveryLinks.get(faultLink.getEventId());
                        // 如果故障已经恢复，事件恢复则取事件恢复时间，否则取故障恢复时间
                        if (Objects.nonNull(reportRecoveryTime)) {
                            // 影响链路的事件恢复时间比故障恢复时间大，则取故障恢复时间
                            endTime = LocalDateTime.parse(recoveryLink.getEndTime(), pattern);
                            faultLink.setEndTime((endTime.isAfter(reportRecoveryTime) ? reportRecoveryTime : endTime).format(pattern));
                        } else if (!isAllRecovery) {
                            // 未全部恢复则设置事件对应的恢复时间
                            faultLink.setEndTime(recoveryLink.getEndTime());
                        }
                    } else {
                        faultLink.setEndTime(recoveryTime);
                    }
                }
            }

            map.put(reportId, list);
        }
        return map;
    }

    @SuppressWarnings("unused")
    @Override
    public List<FaultLinkRouteResult> getFaultLinkRoute(FaultLinkRouteQuery query, User user) {

        List<FaultLinkRouteResult> result = new LinkedList<>();
        // 查询故障节点
        TencentReport tencentReport = engineAlarmServer.selectTencentReportById(query.getReportId());
        if (Objects.isNull(tencentReport)) {
            logger.warn("Invalid TencentReport: {}.", query.getReportId());
            return result;
        }
        // 获取 数据的机构的ID进行查询
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        //处理是否是专线和专线运营商名称
        SpecialDataMatchConfig specialDataMatchConfig = handleSpecialDataZIpAndOperatorNameMap(orgIds);
        // 高频ping判断，更具tracert路劲中是否有丢包数据判断【仅高频会写入丢包数据】
        boolean isHighPing = false;
        String createdata = "";
        // 路径波动
        if (Objects.nonNull(tencentReport.getDataSource()) && tencentReport.getDataSource() == FIGURE_7) {
            FaultLinkRouteResult faultLinkRoute;
            String[] errorIpsDetailStrs = String.valueOf(tencentReport.getErrorIpsDetail()).split(COMMA);
            for (int index = 0, size = errorIpsDetailStrs.length; index < size; index++) {
                faultLinkRoute = new FaultLinkRouteResult();
                String routeIp = errorIpsDetailStrs[index];
                result.add(faultLinkRoute);
                faultLinkRoute.setIP1(routeIp);
                faultLinkRoute.setIsBroken(0);
                faultLinkRoute.setIsBuquan(0);
                // 是否是专线 0：否、1：是
                SpecialDataMatchVo dataMatchVo =
                        specialDataMatchConfig.getDedicatedLineIdentification(index == 0 ? "" : errorIpsDetailStrs[index - 1], routeIp);
                faultLinkRoute.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                faultLinkRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                faultLinkRoute.setSpecialId(dataMatchVo.toSpecialId());
            }
        } else
            {
            // 获取路由故障事件信息
            LogEventRoute eventRoute = engineAlarmServiceHandle.getRouteEventLog(
                    query.getFaultType(),
                    query.getEventId()
            );
            if (Objects.isNull(eventRoute)) {
                logger.error("log EventRoute 为 null : {} - {}.", query.getFaultType(), query.getEventId());
                return result;
            }
            // 获取链路信息
            Link link = engineAlarmServiceHandle.getLinkById(query.getLinkId());
//            Link link = this.faultMapper.getLinkById(query.getLinkId());
            if (link == null) {
                logger.warn("Invalid Link: {}.", query.getLinkId());
                return result;
            }
            Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(query.getLinkId());
            //不可信节点
            Map<String, Boolean> untrustNodes = new HashMap<>(12);
            if (StringUtils.isNotBlank(link.getUntrustNodes())) {
                String[] nodes = link.getUntrustNodes().split(",");
                for (String nodeIp : nodes) {
                    untrustNodes.put(nodeIp, true);
                }
            }
            Integer isReachead = link.getReachead();
            // 来源IP
            String srcIp = StringUtils.isNoneBlank(link.getSourceIp())
                    ? link.getSourceIp()
                    : StringUtils.EMPTY;
            // 添加来源IP
            FaultLinkRouteResult faultLinkRoute = new FaultLinkRouteResult();
            // 查询设备名称
            String deviceName = getDeviceName(link.getId(), srcIp, orgIds);
            faultLinkRoute.setDeviceName(deviceName);
            faultLinkRoute.setIP1(srcIp);
            faultLinkRoute.setIsBroken(0);
            faultLinkRoute.setIsSpecial(0);
            faultLinkRoute.setIsBuquan(0);
            faultLinkRoute.setIsReached(isReachead);
            faultLinkRoute.setSuspect(false);
            result.add(faultLinkRoute);

            // 获取跟踪数据文本信息
            String traceDataText = eventRoute.getTraceData();
            String lastTraceIp = link.getDestIp();
            if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith(LEFT) && traceDataText.endsWith(RIGHT)) {
                JSONArray traceData = JSONArray.parseArray(traceDataText);

                List<TraceRouteData> traceRouteDataAll = new LinkedList<>();
                for (int index = 0, size = traceData.size(); index < size; index++) {
                    TraceRouteData traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
                    if (Objects.isNull(traceRoute)) {
                        continue;
                    }
                    // 探针默认拼接在第一个位置
                    if (size <= 2 && index == 0) {
                        if (Objects.equals(srcIp, traceRoute.getIp())) {
                            logger.info("一开始就中断了，核心程序那边拼接的采集器的IP，平台这边要去掉");
                            continue;
                        }
                    }
                    traceRouteDataAll.add(traceRoute);
                }

                // 最后一条的虚拟地址
                NodeIpDeviceName lastTraceNodeIpDeviceName = null;
                Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
                /*List<Device>  devices = new ArrayList<>();*/
                if (!CollectionUtils.isEmpty(traceRouteDataAll)) {
                    // 查询设备名称
                    BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
                    deviceNameQuery.setLinkId(link.getId());
                    deviceNameQuery.setOrgIds(orgIds);
                    deviceNameQuery.setIpAll(traceRouteDataAll.stream().map(TraceRouteData::getIp).collect(Collectors.toList()));
                    List<NodeIpDeviceName> nodeIpDeviceNames = trendRestTemplateAware.postBatch(deviceNameQuery);
                    if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
                        for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
                            nodeIpDeviceNameCacheMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName.getDeviceName());
                        }
                    }
                    if (StringUtils.isNotBlank(lastTraceIp)) {
                        // 查询左后一个节点是否是虚拟节点
                        VirtualHostNodeQuery nameQuery = new VirtualHostNodeQuery();
                        nameQuery.setLinkId(link.getId());
                        nameQuery.setOrgIds(orgIds);
                        nameQuery.setIps(Lists.newArrayList(lastTraceIp));
                        lastTraceNodeIpDeviceName = trendRestTemplateAware.postVirtualNode(nameQuery);
                    }

                    /*List<Integer> devIds = traceRouteDataAll.stream().filter(tr->null != tr.getDevId()).map(TraceRouteData::getDevId).distinct().collect(Collectors.toList());
                    if(null != devIds && devIds.size() > 0){
                        devices = faultMapper.findDevicesByIds(devIds);
                    }*/
                }
                TraceRouteData traceRoute = null;
                boolean isError = false;
                boolean isLastIpError = false;
                //处理设备类型
                Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds);
                for (int index = 0, size = traceRouteDataAll.size(); index < size; index++) {
                    traceRoute = traceRouteDataAll.get(index);
                    if (!isHighPing && Objects.nonNull(traceRoute.getLoseRate())) {
                        isHighPing = true;
                    }
                    faultLinkRoute = new FaultLinkRouteResult();
                    // 查询设备名称
                    faultLinkRoute.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(traceRoute.getIp(), ""));
                    faultLinkRoute.setIP1(traceRoute.getIp());
                    faultLinkRoute.setIsBroken(0);
                    faultLinkRoute.setIsSpecial(0);
                    faultLinkRoute.setIsBuquan(0);
                    faultLinkRoute.setIsReached(isReachead);
                    faultLinkRoute.setSuspect(untrustNodes.get(traceRoute.getIp()) == null ? false : true);
                    // 设置虚线
                    if (index == (size - 1)) {
                        faultLinkRoute.setDestType(isReachead);
                    }
                    /*if(null != traceRoute.getDevId() && null != devices && devices.size() > 0){
                        for (Device device:devices) {
                            if(traceRoute.getDevId() == device.getId() ){
                                faultLinkRoute.setDeviceType(device.getDeviceType());
                            }
                        }
                    }*/
                    if (index > 0) {
                        TraceRouteData prevTraceRoute = traceRouteDataAll.get(index - 1);
                        if (null != linkDeviceTypeMap && null != linkDeviceTypeMap.get(traceRoute.getIp() + "_" + prevTraceRoute.getIp())) {
                            faultLinkRoute.setDeviceType(linkDeviceTypeMap.get(traceRoute.getIp() + "_" + prevTraceRoute.getIp()));
                            if (null != faultLinkRoute.getDeviceType()) {
                                faultLinkRoute.setTwoDeviceType(faultLinkRoute.getDeviceType());
                            }
                        }
                    }
                    if (isHighPing) {
                        faultLinkRoute.setAvgDelay(NumberUtils.keepPrecisionDouble(traceRoute.getDelay(), 2));
                        faultLinkRoute.setAvgLossValue(NumberUtils.keepPrecisionDouble(traceRoute.getLoseRate() * 100, 2));
                    } else {
                        faultLinkRoute.setAvgDelay(0.0);
                        faultLinkRoute.setAvgLossValue(0.0);
                    }
                    // 是否是专线 0：否、1：是
                    SpecialDataMatchVo dataMatchVo =
                            specialDataMatchConfig.getDedicatedLineIdentification(index == 0 ? "" : traceRouteDataAll.get(index - 1).getIp(), traceRoute.getIp());
                    faultLinkRoute.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                    faultLinkRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                    faultLinkRoute.setSpecialId(dataMatchVo.toSpecialId());

                    //拓扑图中断颜色标记说明，路径（A-B-C-*/不可信-E）：
                    //时延劣化type=4 或者 丢包劣化type=5 传给前端2
                    //1、中断精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（前节点是*或者前节点是不可信）传给前端1
                    //2、中断非精准定位（C-E中断）：-*/不可信-E标红色；type=3 &&（ttl!=1）传给前端3
                    //3、中断非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7传给前端7
                    switch (traceRoute.getType()) {
                        case 3:
                            if (index > 0) {
                                TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(index - 1), TraceRouteData.class);
                                if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                                    faultLinkRoute.setIsBroken(3);
                                    isError = true;
                                } else {
                                    //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                                    faultLinkRoute.setIsBroken(1);
                                    isError = true;
                                }
                            } else {
                                faultLinkRoute.setIsBroken(1);
                                isError = true;
                            }
                            break;
                        case 7:
                            //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                            faultLinkRoute.setIsBroken(7);
                            isError = true;
                            break;
                        case 5:
                            //丢包劣化
                            faultLinkRoute.setIsBroken(2);
                            isError = true;
                            break;
                        case 4:
                            //时延劣化
                            faultLinkRoute.setIsBroken(2);
                            isError = true;
                            break;
                        case 12:
                            //不可信
                            faultLinkRoute.setSuspect(true);
                            break;
                        case 8:
                            // 中断 '*' 的标志
                            faultLinkRoute.setIsBroken(4);
                            isError = true;
                            break;
                        case 9:
                            // 劣化的 '*' 的标志
                            faultLinkRoute.setIsBroken(2);
                            isError = true;
                            break;
                        case 10:
                            // 中断是最后一个节点
                            faultLinkRoute.setIsBroken(0);
                            isLastIpError = true;
                            break;
                        default:
                            break;
                    }
                    if (null == faultLinkRoute.getDeviceType()) {
                        if (null != deviceTypeMap.get(faultLinkRoute.getIP1())) {
                            faultLinkRoute.setDeviceType(deviceTypeMap.get(faultLinkRoute.getIP1()));
                        }
                    }
                    result.add(faultLinkRoute);
                }


                // 目标IP
                String destIp = link.getDestIp();
                // 最后一个点不是目的地，添加目的地节点
                FaultLinkRouteResult lastFaultLinkRoute = result.get(result.size() - 1);
                if (!destIp.equals(lastFaultLinkRoute.getIP1())) {
                    result.add(faultLinkRoute = new FaultLinkRouteResult());
                    // 查询设备名称
                    deviceName = getDeviceName(link.getId(), destIp, orgIds);
                    faultLinkRoute.setDeviceName(deviceName);
                    faultLinkRoute.setIP1(destIp);
                    faultLinkRoute.setIsReached(isReachead);
                    faultLinkRoute.setSuspect(false);
                    faultLinkRoute.setDestType(link.getReachead());
                    // 最后一跳是否是中断
                    /*faultLinkRoute.setIsBroken(7);*/
                    if (1 != link.getReachead() && !isError) {
                        faultLinkRoute.setIsBroken(7);
                    } else if (1 == link.getReachead() && !isError && isLastIpError) {
                        faultLinkRoute.setIsBroken(1);
                    }
                    faultLinkRoute.setIsBuquan(1);
                    // 是否是专线 0：否、1：是
                    SpecialDataMatchVo dataMatchVo =
                            specialDataMatchConfig.getDedicatedLineIdentification(lastFaultLinkRoute.getIP1(), destIp);
                    faultLinkRoute.setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                    faultLinkRoute.setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                    faultLinkRoute.setSpecialId(dataMatchVo.toSpecialId());

					/*if (lastFaultLinkRoute.getIsBroken() == 1) {
						faultLinkRoute.setIsBroken(0);
						faultLinkRoute.setIsBuquan(1);
					} else {
						faultLinkRoute.setIsBroken(1);
						faultLinkRoute.setIsBuquan(0);
					}*/
                }

                // 拼接上虚拟ip
                if (lastTraceNodeIpDeviceName != null) {
                    // 拼接上虚拟ip
                    FaultLinkRouteResult routeResult = new FaultLinkRouteResult();
                    lastFaultLinkRoute = result.get(result.size() - 1);
                    if (Objects.nonNull(lastFaultLinkRoute)) {
                        BeanUtils.copyProperties(lastFaultLinkRoute, routeResult);
                        // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                        if (Objects.nonNull(lastFaultLinkRoute.getIsBroken()) && lastFaultLinkRoute.getIsBroken() == 1) {
                            lastFaultLinkRoute.setIsBroken(3);
                            routeResult.setIsBroken(3);
                        }
                    }
                    routeResult.setDeviceName(StringUtils.defaultIfBlank(lastTraceNodeIpDeviceName.getDeviceName(), ""));
                    routeResult.setVirtualNode(StatusEnum.STATUS1.code());
                    // 重置IP为 *
                    routeResult.setIP1("*");
                    routeResult.setIsSpecial(0);
                    result.add(result.size() - 1, routeResult);
                }
            }


            if (!CollectionUtils.isEmpty(result)) {
                result.get(result.size() - 1).setDeviceType(link.getDeviceType());
            }
            if (!CollectionUtils.isEmpty(result)) {
                for (FaultLinkRouteResult faultLinkRouteResult : result) {
                    faultLinkRouteResult.setShortIp1(faultLinkRouteResult.getIP1());
                }
                // 探针和第一个节点之间的专线匹配逻辑,判断下数据库长度，防止报错了。
                if (result.size() >= FIGURE_2) {
                    // 探针和第一个节点之间的专线匹配逻辑
                    SpecialDataMatchVo dataMatchVo = specialDataMatchConfig.getDedicatedLineIdentification(result.get(0).getIP1(), result.get(1).getIP1());
                    result.get(1).setIsSpecial(dataMatchVo.isSpecialMathState() ? 1 : 0);
                    result.get(1).setOperatorName(StringUtils.defaultString(dataMatchVo.getOperatorName(), ""));
                    result.get(1).setSpecialId(dataMatchVo.toSpecialId());
                }

                // 替换前端的显示值
                result.get(0).setIP1(link.getShowSourceIp());
                result.get(result.size() - 1).setIP1(link.getShowDestIp());
            }
            if (null != link) {
                if (null != link.getReachead() && !CollectionUtils.isEmpty(result)) {
                    result.get(result.size() - 1).setReachead(link.getReachead());
                }
            }
        }
        return result;
    }


    /***
     *   查询匹配专线规则
     */
    private PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules() {
        String pathDedicatedLineMatchRules = faultMapper.getPathDedicatedLineMatchRules();
        if (StringUtils.isBlank(pathDedicatedLineMatchRules)) {
            return PathDedicatedLineMatchRuleType.Z_IP;
        }
        PathDedicatedLineMatchRuleType result = null;
        try {
            Integer matchRule = Integer.valueOf(pathDedicatedLineMatchRules);
            // 默认为 Z 端IP 进行匹配
            result = PathDedicatedLineMatchRuleType.getOrDefault(matchRule);
        } catch (Exception e) {
            logger.error("专线匹配规则 配置有误，请检查表 sys_data_table 是否配置了 pathDedicatedLineMatchRules 字典数据。");
            result = PathDedicatedLineMatchRuleType.Z_IP;
        }
        return result;
    }


    /**
     * 处理是否是专线和专线运营商名称
     * <p>
     * TODO 这里需要建议个缓存数据
     *
     * @param orgIds
     * @return
     */
    private SpecialDataMatchConfig handleSpecialDataZIpAndOperatorNameMap(List<Integer> orgIds) {
        SpecialDataMatchConfig specialDataMatchConfig = new SpecialDataMatchConfig();

        Map<String, String> specialDataIpMap = new HashMap<>();
        specialDataMatchConfig.setSpecialDataIpMap(specialDataIpMap);
        PathDedicatedLineMatchRuleType matchRuleType = queryPathDedicatedLineMatchRules();
        specialDataMatchConfig.setType(matchRuleType);

        //        List<EngineAlarmSpecialDataIpVo> specialDataIpList = faultMapper.getSpecialDataIpList(orgIds);

        SpecialDataNameQuery specialDataNameQuery = new SpecialDataNameQuery();
        specialDataNameQuery.setOrgIds(orgIds);
        // 具体的查询方式参见：com.wdkj.plugs.specialdata.service.impl.SpecialDataOperatorAutoRefreshService
        List<EngineAlarmSpecialDataIpVo> specialDataIpList = faultSpecialDataRestTemplateAware.findSpecialDataOperator(specialDataNameQuery);
        Map<String, String> operatorMap = new HashMap<>(10);
        operatorMap.put("0", "");
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getValue(), dataTable.getLable());
            }
        }
        String defaultOperator = operatorMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
        if (!CollectionUtils.isEmpty(specialDataIpList)) {
            specialDataIpList.forEach(specialData -> {
                String matchIp = specialData.getMatchIp(matchRuleType);
                if (StringUtils.isNotBlank(matchIp)) {
                    String operatorName = "";
                    if (null != specialData.getOperator()) {
                        operatorName = operatorMap.getOrDefault(String.valueOf(specialData.getOperator()), defaultOperator);
                    }
                    specialDataIpMap.put(matchIp, operatorName);
                    specialDataMatchConfig.addSpecialDataIdMap(matchIp, operatorName, specialData.getId());
                }
            });
        }
        return specialDataMatchConfig;
    }


    private Map<String, Integer> handleLinkDeviceTypeMap(Set<Integer> routeIds) {
        List<EngineLinkRouteResultPo> linkRoutePos = engineAlarmServer.queryEngineLinkRouteResultDataByRouteId(Lists.newArrayList(routeIds));
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }

        Set<Integer> deviceIds = linkRoutePos.stream().map(EngineLinkRouteResultPo::getDevId).collect(Collectors.toSet());
        List<Device> devices = faultMapper.findDevicesByIds(Lists.newLinkedList(deviceIds));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<Integer, Integer> deviceDataCacheMap = new HashMap<>(devices.size());
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(linkRoutePos.size());
        // 根据 routeId 进行分组
        Map<Integer, List<EngineLinkRouteResultPo>> linkRouteMap = linkRoutePos.stream().collect(Collectors.groupingBy(EngineLinkRouteResultPo::getRouteId));

        // 这里加上 路径的Id + 加上Ip
        for (Map.Entry<Integer, List<EngineLinkRouteResultPo>> entry : linkRouteMap.entrySet()) {

            List<EngineLinkRouteResultPo> values = entry.getValue();
            Integer key = entry.getKey();
            for (EngineLinkRouteResultPo linkRoutePo : values) {
                Integer deviceType = deviceDataCacheMap.get(linkRoutePo.getDevId());
                if (Objects.nonNull(deviceType)) {
                    linkDeviceTypeMap.put(key + "_" + linkRoutePo.getIp(), deviceType);
                }
            }
        }

        return linkDeviceTypeMap;
    }

    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(Integer routeId) {

        List<EngineLinkRouteResultPo> linkRoutePos = engineAlarmServer.queryEngineLinkRouteResultDataByRouteId(Lists.newArrayList(routeId));
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }

        List<Device> devices = faultMapper.findDevicesByIds(linkRoutePos.stream().map(EngineLinkRouteResultPo::getDevId).collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<Integer, Integer> deviceDataCacheMap = new HashMap<>(devices.size());
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });


        Map<String, Integer> linkDeviceTypeMap = new HashMap<>(linkRoutePos.size());
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            Integer deviceType = deviceDataCacheMap.get(linkRoutePo.getDevId());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(linkRoutePo.getIp() + "_" + linkRoutePo.getCurrIp(), deviceType);
            }
        }
        return linkDeviceTypeMap;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inertTecentHistory(User user, TecentHistorySubmit submit) {
        Integer dealStatus = submit.getDealStatus();
        boolean flag1 = dealStatus != FIGURE_2 && dealStatus != FIGURE_4 && dealStatus != FIGURE_7;
        if (Objects.isNull(dealStatus) || flag1) {
            throw new IllegalArgumentException(localeMessage.getMessage("alarm.statusError"));
        }

        // 查询故障节点
        TencentReport tencentReport = engineAlarmServer.selectTencentReportById(submit.getReportId());
        if (Objects.isNull(tencentReport)) {
            throw new IllegalArgumentException(localeMessage.getMessage("alarm.failureNotExist"));
        }

        if (dealStatus == FIGURE_2) {
            List<TencentReportTrackMsg> list = faultMapper.getRepeatHistoryTrack(4, submit.getReportId());
            if (!CollectionUtils.isEmpty(list)) {
                throw new IllegalArgumentException(localeMessage.getMessage("alarm.failureExist"));
            }
            if (Objects.nonNull(tencentReport.getDealStatus()) && (tencentReport.getDealStatus() == FIGURE_1 || tencentReport.getDealStatus() == FIGURE_7)) {
                TencentReport report = new TencentReport();
                report.setId(submit.getReportId());
                report.setDealStatus(dealStatus);
                int i = faultMapper.updateTencentReportType(report);
                if (i == 0) {
                    faultMapper.updateHisTencentReportType(report);
                }
            }
        } else if (dealStatus == FIGURE_4) {
            // 修改故障状态和结束时间
            TencentReport report = new TencentReport();
            report.setId(submit.getReportId());
            report.setDealStatus(dealStatus);
//            report.setFaultEndtime(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
            report.setFaultEndtimeLong(Long.valueOf(DateUtil.getNowTime()));
            int i = faultMapper.updateTencentReportType(report);
            // 修改告警附加表的时间
            EngineAlarmDerivePO alarmDerivePO = new EngineAlarmDerivePO();
            alarmDerivePO.setAlarmEndTime(report.getFaultEndtimeLong());
            EngineAlarmDeriveQuery alarmDeriveQuery = new EngineAlarmDeriveQuery();
            alarmDeriveQuery.setAlarmId(submit.getReportId());
            engineAlarmServer.updateAlarmDeriveData(alarmDerivePO, alarmDeriveQuery);
            if (i == 0) {
                faultMapper.updateHisTencentReportType(report);
                engineAlarmServer.updateAlarmDeriveHisData(alarmDerivePO, alarmDeriveQuery);
            }
        }

        TencentReportTrackMsg reportTrack = new TencentReportTrackMsg();
        reportTrack.setUid(user.getId());
        reportTrack.setReportId(submit.getReportId());
        reportTrack.setContent(submit.getContent());
        reportTrack.setDealStatus(submit.getDealStatus());
        reportTrack.setCreateTs((int) Math.floor(System.currentTimeMillis() / 1000));
        reportTrack.setShowToClient(user.getOrgId());
        faultMapper.saveTecentReportTrack(reportTrack);
    }


    @Override
    public void exportFaultXlsx(User user, String userAgent, HttpServletResponse response, FaultBigVersionQuery export) throws Exception {
        final Integer exportType = Objects.isNull(export.getFaultType()) ? 0 : export.getFaultType();
        export.setPageNo(1);
        export.setPageSize(1000000);
        export.setExportExcelOperate(true);
        PageList<EngineAlarmVo> pageList = engineAlarmServer.page(user, export);

        List<List<Object>> datas = Lists.newLinkedList();

        Map<String, String> map = new HashMap<>(10);
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                map.put(dataTable.getValue(), dataTable.getLable());
            }
        }

        if (!CollectionUtils.isEmpty(pageList)) {

            datas = pageList.stream().map(engineAlarmVo -> {
                List<Object> rows = new LinkedList<>();
                // 故障开始时间
                rows.add(engineAlarmVo.getFaultStartTime());
                if (!NET_COLLECTOR_OFFLINE.equals(exportType) && !NET_SYSTEM_ALARM.equals(exportType)) {
                    // 故障类型
                    rows.add(EngineAlarmUtils.getFaultTypeStr(engineAlarmVo.getFaultType()));
                }
                // 网络故障输出不同的字段
                if (NET_FAULT.equals(exportType) || NET_BROKEN.equals(exportType) ||
                        NET_DELAY.equals(exportType) || NET_LOSS.equals(exportType)) {

                    rows.add(EngineAlarmUtils.getSpecialLineStr(engineAlarmVo.getIsSpecialLine()));
                    String defaultIsp = map.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
                    rows.add(map.getOrDefault(String.valueOf(engineAlarmVo.getOperator()), defaultIsp));

                    rows.add(engineAlarmVo.getOrgName());
                    // 处理疑似故障点：当fault_type字段类型为7：路由波动  8：紧急通知时导出置为空，其他类型逗号分隔
                    String errorIps = engineAlarmVo.getErrorIps();
                    if (StringUtils.isNotBlank(errorIps)) {
                        Integer faultType = engineAlarmVo.getFaultType();
                        if (FaultTypeEnum.ROUTE_WAVE.code() == faultType ||
                                FaultTypeEnum.URGENT_ALARM.code() == faultType) {
                            errorIps = StringUtils.EMPTY;
                        } else {
                            if (StringUtils.isNotBlank(errorIps) && errorIps.contains(COMMA)) {
                                errorIps = errorIps.split(",", 2)[0];
                            }
                        }
                    }
                    rows.add(errorIps);
                    rows.add(StringUtils.defaultIfBlank(engineAlarmVo.getFaultDesc(), ""));
                    rows.add(engineAlarmVo.getLinkNum());
                    rows.add(StringUtils.defaultIfBlank(engineAlarmVo.getDealDuration(), ""));
                    rows.add(EngineAlarmUtils.getRecoveryedStr(engineAlarmVo.getRecoveryed()));
                    rows.add(EngineAlarmUtils.getDealStatusStr(engineAlarmVo.getDealStatus()));
                } else if (NET_URGENT.equals(exportType)) {
                    rows.add(StringUtils.defaultIfBlank(engineAlarmVo.getFaultDesc(), ""));
                } else if (NET_WAVE.equals(exportType)) {
                    rows.add(EngineAlarmUtils.getSpecialLineStr(engineAlarmVo.getIsSpecialLine()));
                    rows.add(engineAlarmVo.getOrgName());
                    rows.add(engineAlarmVo.getFaultDesc());
                } else if (NET_CONGESTION.equals(exportType) || NET_CONGESTION_PORT.equals(exportType) || NET_SPECIAL_PORT_JAM.equals(exportType)) {
                    rows.add(EngineAlarmUtils.getSpecialLineStr(engineAlarmVo.getIsSpecialLine()));
                    String defaultIsp = map.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
                    rows.add(map.getOrDefault(String.valueOf(engineAlarmVo.getOperator()), defaultIsp));
                    rows.add(engineAlarmVo.getOrgName());
                    rows.add(engineAlarmVo.getFaultDesc());
                    rows.add(engineAlarmVo.getDealDuration());
                    rows.add(EngineAlarmUtils.getRecoveryedStr(engineAlarmVo.getRecoveryed()));
                } else if (NET_COLLECTOR_OFFLINE.equals(exportType) || NET_SYSTEM_ALARM.equals(exportType)) {
                    // 采集器离线
                    rows.add(engineAlarmVo.getOrgName());
                    rows.add(engineAlarmVo.getFaultDesc());
                    rows.add(engineAlarmVo.getDealDuration());
                    rows.add(EngineAlarmUtils.getRecoveryedStr(engineAlarmVo.getRecoveryed()));
                } else if (NET_ILLEGAL_DEVICE_ACCESS.equals(exportType)) {
                    // 非法设备告警
                    rows.add(engineAlarmVo.getFaultDesc());
                    rows.add(EngineAlarmUtils.getRecoveryedCheckStr(engineAlarmVo.getDealStatus()));
                } else if (DEVICE_PORT_STATUS_ALARM.equals(exportType)) {
                    // 设备状态告警
                    rows.add(engineAlarmVo.getOrgName());
                    rows.add(engineAlarmVo.getFaultDesc());
                }
                return rows;
            }).collect(Collectors.toList());
        }
        String[] titles = null;
        if (NET_FAULT.equals(exportType) || NET_BROKEN.equals(exportType) || NET_DELAY.equals(exportType) || NET_LOSS.equals(exportType)) {
            titles = new String[]{
                    EnumTypeHandleUtils.getMessage("alarm.startTime"), EnumTypeHandleUtils.getMessage("alarm.faultType"), EnumTypeHandleUtils.getMessage("alarm.faultDelimiting"), EnumTypeHandleUtils.getMessage("alarm.operator"), EnumTypeHandleUtils.getMessage("alarm.orgName"),
                    EnumTypeHandleUtils.getMessage("alarm.suspectedFaultyNode"), EnumTypeHandleUtils.getMessage("alarm.faultPhenomenon"), EnumTypeHandleUtils.getMessage("alarm.influencePaths"), EnumTypeHandleUtils.getMessage("alarm.faultDuration"), EnumTypeHandleUtils.getMessage("alarm.faultState"), EnumTypeHandleUtils.getMessage("alarm.workStatus")
            };
        } else if (NET_URGENT.equals(exportType)) {
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"), localeMessage.getMessage("alarm.faultType"), localeMessage.getMessage("alarm.faultPhenomenon")
            };
        } else if (NET_WAVE.equals(exportType)) {
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"), localeMessage.getMessage("alarm.faultType"), localeMessage.getMessage("alarm.faultDelimiting"), localeMessage.getMessage("alarm.orgName"), localeMessage.getMessage("alarm.faultPhenomenon")
            };

        } else if (NET_CONGESTION.equals(exportType) || NET_CONGESTION_PORT.equals(exportType) || NET_SPECIAL_PORT_JAM.equals(exportType)) {
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"), localeMessage.getMessage("alarm.faultType"), localeMessage.getMessage("alarm.faultDelimiting"), localeMessage.getMessage("alarm.operator"), localeMessage.getMessage("alarm.orgName"),
                    localeMessage.getMessage("alarm.faultPhenomenon"), localeMessage.getMessage("alarm.faultDuration"), localeMessage.getMessage("alarm.faultState")
            };
        } else if (NET_COLLECTOR_OFFLINE.equals(exportType) || NET_SYSTEM_ALARM.equals(exportType)) {
            // 采集器离线
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"),
                    localeMessage.getMessage("alarm.orgName"),
                    localeMessage.getMessage("alarm.faultPhenomenon"),
                    localeMessage.getMessage("alarm.faultDuration"),
                    localeMessage.getMessage("alarm.faultState")
            };
        } else if (NET_ILLEGAL_DEVICE_ACCESS.equals(exportType)) {
            // 非法设备告警
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"),
                    localeMessage.getMessage("alarm.faultType"),
                    localeMessage.getMessage("alarm.faultPhenomenon"),
                    localeMessage.getMessage("legalresourcepool.alarmStatus")
            };
        } else if (NET_ILLEGAL_DEVICE_ACCESS.equals(exportType)) {
            // 非法设备告警
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"),
                    localeMessage.getMessage("alarm.faultType"),
                    localeMessage.getMessage("alarm.orgName"),
                    localeMessage.getMessage("alarm.faultPhenomenon")
            };
        } else if (DEVICE_PORT_STATUS_ALARM.equals(exportType)) {
            // 端口状态告警
            titles = new String[]{
                    localeMessage.getMessage("alarm.startTime"),
                    localeMessage.getMessage("alarm.faultType"),
                    localeMessage.getMessage("alarm.orgName"),
                    localeMessage.getMessage("alarm.faultPhenomenon")
            };
        }

        OutputStream stream = null;

        try {
            Workbook workbook = new XSSFWorkbook();

            // 生成一个表格
            Sheet sheet = workbook.createSheet();
            workbook.setSheetName(0, localeMessage.getMessage("alarm.faults"));
            // 设置表格默认列宽度为20个字节
            sheet.setDefaultColumnWidth((short) 55);

            for (int i = 0, size = titles.length; i < size; i++) {
                sheet.setColumnWidth(i, 256 * 20);
                if (titles[i].equals(EnumTypeHandleUtils.getMessage("alarm.faultPhenomenon"))) {
                    sheet.setColumnWidth(i, 512 * 20);
                }
            }
            // 生成一个样式
            CellStyle style = workbook.createCellStyle();
            // 设置这些样式
            style.setFillForegroundColor(HSSFColor.PALE_BLUE.index);
            style.setFillPattern(XSSFCellStyle.SOLID_FOREGROUND);
            style.setBorderBottom(XSSFCellStyle.BORDER_THIN);
            style.setBorderLeft(XSSFCellStyle.BORDER_THIN);
            style.setBorderRight(XSSFCellStyle.BORDER_THIN);
            style.setBorderTop(XSSFCellStyle.BORDER_THIN);
            style.setAlignment(XSSFCellStyle.ALIGN_CENTER);
            // 生成一个字体
            Font font = workbook.createFont();
            font.setColor(HSSFColor.BLACK.index);
            font.setFontHeightInPoints((short) 12);
            font.setBoldweight(XSSFFont.BOLDWEIGHT_BOLD);
            // 把字体应用到当前的样式
            style.setFont(font);

            // 指定当单元格内容显示不下时自动换行
            style.setWrapText(true);

            // 产生表格标题行
            Row row = sheet.createRow(0);
            for (int index = 0, size = titles.length; index < size; index++) {
                Cell cell = row.createCell((short) index);
                cell.setCellStyle(style);
                RichTextString text = new XSSFRichTextString(titles[index]);
                cell.setCellValue(text.toString());
            }
            CellStyle contextStyle = workbook.createCellStyle();
            contextStyle.setWrapText(true);
            // 遍历集合数据，产生数据行
            if (!CollectionUtils.isEmpty(datas)) {
                int index = 1, cellIndex;
                Cell cell;
                for (List<Object> data : datas) {
                    row = sheet.createRow(index);
                    cellIndex = 0;
                    for (Object rowData : data) {
                        cell = row.createCell((short) cellIndex++);
                        cell.setCellValue(handleStr(Objects.nonNull(rowData) ? String.valueOf(rowData) : StringUtils.EMPTY));
                        cell.setCellStyle(contextStyle);
                    }
                    index++;
                }
            }

            String fileName = localeMessage.getMessage("alarm.faults");
            if (StringUtils.contains(userAgent, MSIE)) {
                fileName = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileName = new String(fileName.getBytes("UTF-8"), "ISO-8859-1");
            }
            response.setCharacterEncoding("UTF-8");
            response.setContentType("application/x-download;charset=UTF-8");
            response.addHeader("Content-Disposition", "attachment; filename=" + fileName + ".xls");
            // Swagger根据版本实现不同。导出数据出错或乱码时可直接输出文件调试
            //FileOutputStream output = new FileOutputStream("d:\\workbook.xls");
            //workbook.write(output);
            //output.flush();
            //output.close();
            stream = response.getOutputStream();
            workbook.write(stream);
            stream.flush();
        } catch (IOException e) {
            logger.error("执行失败 error => ", e);
        } finally {
            if (stream != null) {
                IOUtils.closeQuietly(stream);
            }

        }
    }

    private String handleStr(String str) {
        int maxLength = 30000; // 字符串最大长度

        // 将原始字符串转换为字节数组
        byte[] bytes = str.getBytes(StandardCharsets.UTF_8);

        // 如果字符串长度超过最大长度，进行截取
        if (bytes.length > maxLength) {
            // 截取字节数组
            byte[] subBytes = Arrays.copyOfRange(bytes, 0, maxLength);

            // 将字节数组转换为字符串
            return new String(subBytes, StandardCharsets.UTF_8);
        } else {
            // 字符串长度未超过最大长度，无需截取
            return str;
        }
    }

    Double maxy = 100.0;
    private Map<Integer, Map<Integer, String>> starMap = new HashMap<>(32);

    /***
     * 加载 ip 的中文名称
     */
    private Map<String, VPathTopoInterfaceVo> initIpName(List<LinkRoutePath> routePathList, User user) {
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);

        Map<String, VPathTopoInterfaceVo> interfaceVoHashMap = new LinkedHashMap<>();

        if (!CollectionUtils.isEmpty(routePathList)) {
            Map<String, Set<String>> traceRouteMap = new LinkedHashMap<>();
            for (LinkRoutePath routePath : routePathList) {
                String key = routePath.getProbeIp() + "_" + routePath.getLinkId() + "_" + routePath.getOrgId();
                traceRouteMap.putIfAbsent(key, Sets.newHashSet());
                String path = routePath.getRoutePath();
                String[] ipArr = path.split(",");
                for (String ip : ipArr) {
                    if (!"*".equals(ip)) {
                        traceRouteMap.get(key).add(ip);
                    }
                }
            }

            for (Map.Entry<String, Set<String>> entrty : traceRouteMap.entrySet()) {

                String[] key = entrty.getKey().split("_");

                BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
                deviceNameQuery.setLinkId(Integer.valueOf(key[1]));
                /*deviceNameQuery.setOrgIds(Lists.newArrayList(Integer.valueOf(key[2])));*/
                deviceNameQuery.setOrgIds(orgIds);
                deviceNameQuery.setIpAll(Lists.newArrayList(entrty.getValue()));
                List<NodeIpDeviceName> nodeIpDeviceNames = trendRestTemplateAware.postBatch(deviceNameQuery);
                if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
                    interfaceVoHashMap.putAll(nodeIpDeviceNames.stream()
                            .collect(Collectors.toMap(t -> {
                                        return key[0] + "_" + t.getIp();
                                    },
                                    t -> {
                                        VPathTopoInterfaceVo interfaceVo = new VPathTopoInterfaceVo();
                                        interfaceVo.setInterfaceIp(t.getIp());
                                        interfaceVo.setDeviceName(t.getDeviceName());
                                        return interfaceVo;
                                    })));
                }

            }
        }


        return interfaceVoHashMap;
    }

    public void exportFaultLinkList(User user, String userAgent, HttpServletResponse response, FaultBigVersionQuery export) throws Exception {

    }


    @Override
    public VNodeTopologyResult fluctuationsTopo(List<LinkRoutePath> routePathList, User user) throws IOException, ClassNotFoundException {
        for (LinkRoutePath linkRoutePath : routePathList) {
            // 判断是否有重复的IP(如果有重复的IP，就在IP后面拼接_routing_序号)，如果有就重新编个号，防止算法出现问题
            Map<String, Integer> countMap = new HashMap<>();
            if (linkRoutePath.getRoutePath() != null) {

                String[] ipArr = linkRoutePath.getRoutePath().split(",");
                String[] newIpArr = new String[ipArr.length];
                for (int i = 0; i < ipArr.length; i++) {
                    String ip = ipArr[i];
                    if (!StringUtils.equals("*", ip)) {
                        if (!countMap.containsKey(ip)) {
                            countMap.put(ip, 0);
                        } else {
                            int count = countMap.get(ip);
                            countMap.put(ip, ++count);
                            ip = ip + BaseConstant.ROUTING_FLUCTUATION_KEY + count;
                        }
                    }
                    newIpArr[i] = ip;
                }
                linkRoutePath.setRoutePath(StringUtils.join(newIpArr, ","));
                ipArr = newIpArr;

                String destIp = ipArr[ipArr.length - 1];
                String tDestIp = faultMapper.getDestIpByRoute(linkRoutePath.getLinkId());
                if (tDestIp != null && !destIp.equals(tDestIp)) {
                    linkRoutePath.setRoutePath(linkRoutePath.getRoutePath() + "," + tDestIp);
                }
            }
        }
        getStarMap();
        maxy = 100.0;
        //查询该机构或该用户的拓扑
        if (CollectionUtils.isEmpty(routePathList)) {
            return null;
        }

        List<VNodeRouteVo> vNodeRouteVos = new LinkedList<>();

        Map<String, VNodesVo> nodeMap = new HashMap<>(12);
        HashMap<String, VNodeRouteVo> nodeRouteVoMap = new HashMap<>(12);
        List<String> starList = new LinkedList<>();
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
    /*Map<String, VPathTopoInterfaceVo> interfaceVoHashMap = initIpName(routePathList,user);
    ;*/
        List<String> probeList = new LinkedList<>();


        // routeId+"_"+ip
        Map<String, Integer> linkDeviceTypeMap = new HashMap<>();
        Set<Integer> linkIds = routePathList.stream().filter(linkRoutePath -> Objects.nonNull(linkRoutePath.getLinkId())).map(LinkRoutePath::getLinkId).collect(Collectors.toSet());
        if (!CollectionUtils.isEmpty(linkIds)) {
            // 查询二层设备设备
            linkDeviceTypeMap = handleLinkDeviceTypeMap(linkIds);
        }

        Map<Integer, Integer> taskDestTypeMap = new HashMap<>();
        List<Integer> routeIds = routePathList.stream().filter(rp -> null != rp.getLinkId()).map(rp -> rp.getLinkId()).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(routeIds)) {
            List<LinkRoutePath> taskDestTypes = faultMapper.findTaskDestTypeByRouteIds(routeIds);
            if (!CollectionUtils.isEmpty(taskDestTypes)) {
                for (LinkRoutePath taskDestType : taskDestTypes) {
                    taskDestTypeMap.put(taskDestType.getLinkId(), taskDestType.getTaskDestType());
                }
            }
        }
        // 拼接虚拟节点
        for (
                LinkRoutePath linkRoutePath : routePathList) {
            if (StringUtils.isBlank(linkRoutePath.getRoutePath())) {
                continue;
            }
            Integer linkId = linkRoutePath.getLinkId();
            List<String> ipArr = Lists.newArrayList(linkRoutePath.getRoutePath().split(","));
            // 查询虚拟节点
            NodeIpDeviceName nodeIpDeviceNameVirtualNode = queryVirtualNode(linkId, ipArr.get(ipArr.size() - 1), orgIds);
            if (nodeIpDeviceNameVirtualNode != null) {
                linkRoutePath.setVirtualNode(1);
                linkRoutePath.setVirtualNodeAliases(nodeIpDeviceNameVirtualNode.getDeviceName());
                ipArr.add(ipArr.size() - 1, STRING_INVALID);
                linkRoutePath.setRoutePath(StringUtils.join(ipArr, ","));
            }

        }


        Map<String, String> getherNameMap = new HashMap<>(3);
        Integer linkIdOld = null;
        //处理设备类型
        Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(orgIds);
        HashMap<String, VNodeRouteVo> currentNodeRouteVoMap = new HashMap<>(12);
        boolean beforeLink = true;
        for (
                int x = 0, size = routePathList.size();
                x < size; x++) {

            Integer originalLinkId = routePathList.get(x).getLinkId();

            linkIdOld = routePathList.get(x).getLinkId();
            // fixed 下面这句代码很重要，不能删除，不能交换位置。
            routePathList.get(x).setLinkId(x);
            // ------------------------------------------
            LinkRoutePath routePath = routePathList.get(x);
            String path = routePath.getRoutePath();
            String probeIp = routePath.getProbeIp();
            String virtualNodeAliases = routePath.getVirtualNodeAliases();
            Integer linkId = routePathList.get(x).getLinkId();

            Integer orgId = routePath.getOrgId();

            //处理不可信节点
            HashMap<String, Boolean> untrustNodeMap = new HashMap<>(12);
            if (routePath.getUntrustNodes() != null) {
                String[] nodes = routePath.getUntrustNodes().split(",");
                for (String nodeIp : nodes) {
                    untrustNodeMap.put(nodeIp + "_" + probeIp, true);
                }
            }
            if (StringUtils.isBlank(path)) {
                continue;
            }

            // 查询二层设备设备
//            Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(linkIdOld);

            String[] ipArr = path.split(",");

            ArrayList<VNodeRouteVo> routeVoList = new ArrayList<>();
            String lastyesIp = "";
            Integer deviceType = null;
            Integer virtualNodeState = 0;
            for (int j = 0; j < ipArr.length; j++) {

                String ip = ipArr[j];

                virtualNodeState = 0;

                // 是否是 虚拟节点
                if (STRING_INVALID.equalsIgnoreCase(ip)) {
                    virtualNodeState = 1;
                }

                if (j == 0) {
                    lastyesIp = ipArr[0];
                } else if (!"*".equals(ipArr[j - 1])) {
                    lastyesIp = ipArr[j - 1];
                }
//                // 需要查看该节点前后是否均为星号
//                else if ((j +1) < ipArr.length && !"*".equals(ipArr[j + 1])) {
//                    lastyesIp = ipArr[j - 1];
//                }

                boolean flag = false;


                deviceType = linkDeviceTypeMap.getOrDefault(linkIdOld + "_" + ip, null);

                if (j == 0) {
                    // 加个缓存
                    String key = orgId + "_" + ip;
                    String probeName = getherNameMap.get(key);
                    if (StringUtils.isEmpty(probeName)) {
                        SysGether sysGether = faultMapper.getProbeName(ip, Lists.newArrayList(orgId));
                        if (Objects.nonNull(sysGether)) {
                            probeName = sysGether.getName();
                        } else {
                            probeName = "";
                        }
                        getherNameMap.put(key, probeName);
                    }
                    //封装探针ip
                    String ipId = probeIp + "_" + ip;
                    flag = nodeMap.containsKey(ipId);
                    if (flag) {
                        VNodesVo vNodesVo = nodeMap.get(ipId);
                        ipId = vNodesVo.getId();
                        vNodesVo.getLevel().add(j);
                    } else {
                        VNodesVo nodesVo = new VNodesVo();
                        nodesVo.setValue(ip);
                        nodesVo.setNodeId(ip);
                        nodesVo.setId(ipId);
                        nodesVo.getLevel().add(j);
                        nodesVo.setType(1);
                        nodesVo.setProbeIp(probeIp);
                        nodesVo.setAliases(probeName);
                        nodesVo.setOrgId(x);
                        nodesVo.setSuspect(false);
                        nodesVo.setTwoDeviceType(deviceType);
                        nodesVo.setVirtualNode(virtualNodeState);
                        nodeMap.put(ipId, nodesVo);
                    }

                    VNodeRouteVo sourceRoute = new VNodeRouteVo();
                    sourceRoute.setId(x + "_" + j);
                    sourceRoute.setParentId("0");
                    sourceRoute.setSource(ipId);
                    sourceRoute.setSourceIp(ip);
                    sourceRoute.setPreIp(ip);
//                    sourceRoute.getLinkIds().add(linkId);
                    sourceRoute.setSuspect(false);
                    sourceRoute.setTwoDeviceType(deviceType);
                    sourceRoute.setVirtualNode(virtualNodeState);
                    routeVoList.add(sourceRoute);
                    continue;
                }

                if ("*".equals(ip)) {
                    starList.add(ip);
                } else {

                    if (starList.size() > 0) {
                        Map<Integer, String> map = starMap.get(starList.size());
                        String preIp = "";
                        // 连线星号个数
                        Integer count = starList.size();
                        for (int i = 0; i < starList.size(); i++) {
                            VNodeRouteVo upRoute = routeVoList.get(routeVoList.size() - 1);
                            if (i == 0) {
                                preIp = upRoute.getSourceIp();
                            }
//                            String starId = probeIp + "_" + map.get(i + 1) + "_" + linkId + "_" + (j - count);
                            String starId = probeIp + "_" + lastyesIp + "_" + (i + 1);
                            String starValue = starList.get(i);

                            upRoute.setTarget(starId);
                            upRoute.setTargetIp(starValue);
                            upRoute.setCurIp(ip);
                            upRoute.setBeforeLink(beforeLink);
                            VNodeRouteVo routeVo = nodeRouteVoMap.get(upRoute.getSource() + "_" + upRoute.getTarget());
                            String routeId;
                            if (routeVo == null) {
                                nodeRouteVoMap.put(upRoute.getSource() + "_" + upRoute.getTarget(), upRoute);
                                routeId = upRoute.getId();
                            } else {
                                routeId = routeVo.getId();
//                                routeVo.getLinkIds().add(linkId);
                            }
                            if (!beforeLink) {
                                currentNodeRouteVoMap.put(upRoute.getSourceIp() + "_" + upRoute.getTargetIp(), upRoute);
                            }
                            VNodeRouteVo currRoute = new VNodeRouteVo();
                            // 存在连续星号时，j-count确定具体位置，以便后续进行星号过滤
                            currRoute.setId(x + "_" + (j - count) + "_" + i);
                            count--;
                            currRoute.setParentId(routeId);
                            currRoute.setSource(starId);
                            currRoute.setSourceIp(starValue);
                            currRoute.setPreIp(preIp);
                            currRoute.setCurIp(ip);
//                            currRoute.getLinkIds().add(linkId);
                            currRoute.setSuspect(false);
                            currRoute.setTwoDeviceType(deviceType);
                            currRoute.setVirtualNode(virtualNodeState);
                            routeVoList.add(currRoute);

                            VNodesVo starNode = new VNodesVo();
                            starNode.setValue(starValue);
                            starNode.setProbeIp(probeIp);
                            starNode.setId(starId);
                            starNode.setNodeId(lastyesIp + "_" + (i + 1) + "_" + linkId);
                            starNode.setOrgId(x);
                            starNode.setSuspect(false);
                            starNode.getLevel().add(j - starList.size() + i);
                            starNode.setTwoDeviceType(deviceType);
                            starNode.setVirtualNode(virtualNodeState);
                            Map<String, String> map1 = new HashMap<>();
                            // 暂2024年4月28日 暂时先屏蔽掉代码（后面修改）
                            // 过滤多余星号节点
//                            boolean addFlag = true;
//                            for (Map.Entry<String, VNodesVo> stringVNodesVoEntry : nodeMap.entrySet()) {
//                                String key = stringVNodesVoEntry.getKey();
//                                String[] parts = key.split("_");
//                                if (parts.length >= 3) {
//                                    // 拿到j
//                                    String s = map1.get(parts[3]);
//                                    if (ObjectUtils.isEmpty(s)) {
//                                        map1.put(s, s);
//                                        addFlag = false;
//                                    }
//                                }
//                            }
//                            if (addFlag) {
                            nodeMap.put(starId, starNode);
//                            }
                        }
                        starList.clear();
                    }
                    String currUid = probeIp + "_" + ip;
                    if (flag) {
                        VNodesVo vNodesVo = nodeMap.get(currUid);
                        currUid = vNodesVo.getId();
                        vNodesVo.getLevel().add(j);
                    } else {
                        VNodesVo nodesVo = new VNodesVo();
                        nodesVo.setValue(ip);
                        nodesVo.setProbeIp(probeIp);
                        nodesVo.setNodeId(ip);
                        nodesVo.setId(currUid);
                        nodesVo.getLevel().add(j);
                        nodesVo.setType(2);
                        nodesVo.setOrgId(x);
                        nodesVo.setSuspect(untrustNodeMap.get(ip + "_" + probeIp) == null ? false : true);
                        nodesVo.setVirtualNode(virtualNodeState);
                        // 显示优先级：目标名称>设备名称>接口名称
//                        String nodeAlias = dealNodeAlias(ip, currUid, interfaceVoHashMap, Lists.newArrayList(orgId),linkId);
                        // penglei 2023-06-25 11:42
                        // 任务目标名称>设备管理的设备名称（注意映射探针，设备IP匹配）> 关联显示的设备名称（注意映射探针，使用接口IP匹配）
                        String nodeAlias = "";
                        if (virtualNodeState == 1) {
                            nodeAlias = virtualNodeAliases;
                        } else {
                            nodeAlias = setNodeAlias(originalLinkId, ip, orgIds);
                        }
                        nodesVo.setAliases(nodeAlias);
                        nodesVo.setTwoDeviceType(deviceType);
                        nodeMap.put(currUid, nodesVo);
                    }
                    VNodeRouteVo upRoute = routeVoList.get(routeVoList.size() - 1);
                    upRoute.setTarget(currUid);
                    upRoute.setTargetIp(ip);

                    upRoute.setCurIp(ip);
                    upRoute.setBeforeLink(beforeLink);
//                    preIp = upRoute.getSourceIp();
                    VNodeRouteVo routeVo = nodeRouteVoMap.get(upRoute.getSource() + "_" + upRoute.getTarget());
                    String routeId;
                    if (routeVo == null) {
                        nodeRouteVoMap.put(upRoute.getSource() + "_" + upRoute.getTarget(), upRoute);
                        routeId = upRoute.getId();
                    } else {
                        routeId = routeVo.getId();
//                        routeVo.getLinkIds().add(linkId);
                    }
                    if (!beforeLink) {
                        currentNodeRouteVoMap.put(upRoute.getSourceIp() + "_" + upRoute.getTargetIp(), upRoute);
                    }
                    VNodeRouteVo currRoute = new VNodeRouteVo();
                    currRoute.setId(x + "_" + j);
                    currRoute.setParentId(routeId);
                    currRoute.setSource(currUid);
                    currRoute.setSourceIp(ip);
                    currRoute.setPreIp(ip);
//                    currRoute.getLinkIds().add(linkId);
                    currRoute.setSuspect(untrustNodeMap.get(ip + "_" + probeIp) == null ? false : true);
                    currRoute.setVirtualNode(virtualNodeState);
                    currRoute.setTwoDeviceType(deviceType);

                    routeVoList.add(currRoute);

                }
            }
            vNodeRouteVos.addAll(routeVoList);
            beforeLink = false;
        }

        List<VNodesVo> vNodesVos1 = removeNode(new ArrayList<>(nodeMap.values()));
        List<VNodeRouteVo> vNodeRouteVos1 = new ArrayList<>(nodeRouteVoMap.values());

        // 处理节点列表，剔除符合条件的节点
        // 处理连线列表，优化合并后的节点连线
        List<VNodesVo> updatedNodes = retainLargerXNodes(vNodesVos1, vNodeRouteVos1);

        vNodesVos1 = this.findTopoXY(updatedNodes, routePathList);
        handleIconShowType(taskDestTypeMap, vNodesVos1, deviceTypeMap);

        //处理原路径的线路显示灰色处理，
        handleRouteFluctuationsShowGray(currentNodeRouteVoMap, vNodeRouteVos1);
        // 处理重复IP的问题
        handleNodesVo(vNodesVos1);
        return new VNodeTopologyResult(vNodesVos1, vNodeRouteVos1);

    }

    // 替换重复IP(如果有重复的IP，就在IP后面拼接_routing_序号)，方便前端显示
    private void handleNodesVo(List<VNodesVo> vNodesVos1) {
        if (CollectionUtils.isEmpty(vNodesVos1)) {
            return;
        }
        vNodesVos1.forEach(vNodesVo -> {
            String value = vNodesVo.getValue();
            if (StringUtils.isNotBlank(value) && value.contains(ROUTING_FLUCTUATION_KEY)) {
                value = value.split(ROUTING_FLUCTUATION_KEY)[0];
                vNodesVo.setValue(value);
            }
        });
    }

    /**
     * 处理原路径的线路显示灰色处理
     * 找原路径的线路跟新路径对比，原路径跟新路径不重合则线路显示灰色
     *
     * @param currentNodeRouteVoMap
     * @param vNodeRouteVos1
     */
    private void handleRouteFluctuationsShowGray(HashMap<String, VNodeRouteVo> currentNodeRouteVoMap, List<VNodeRouteVo> vNodeRouteVos1) {
        for (VNodeRouteVo vo : vNodeRouteVos1) {
            vo.setRouteFluctuationsShowGray(false);
            if (null != vo.getBeforeLink() && vo.getBeforeLink()) {
                String key = vo.getSourceIp() + "_" + vo.getTargetIp();
                if (!currentNodeRouteVoMap.containsKey(key)) {
                    vo.setRouteFluctuationsShowGray(true);
                }
            }
        }
    }

    private static List<VNodesVo> retainLargerXNodes(List<VNodesVo> nodes, List<VNodeRouteVo> routes) {
        Map<String, VNodesVo> maxXMap = new HashMap<>();
        // 被剔除的星号节点
        Map<String, VNodesVo> map = new HashMap<>();// k-覆盖标志 v-覆盖和被覆盖值
        List<List<Map<String, VNodesVo>>> delNodes = new ArrayList<>();
        for (VNodesVo node : nodes) {
            String[] parts = node.getId().split("_");
            String yIndex = null;
            String xCandidate = null;
            try {
                // fixed:注意：parts.length 等于 5 这种情况，针对于 nat 的IP地址
                if (parts.length >= 5) {
                    yIndex = parts[5];// 下标位置
                    xCandidate = parts[4];// 路径号
                } else {
                    yIndex = parts[4];// 下标位置
                    xCandidate = parts[3];// 路径号
                }
            } catch (Exception e) {
                // 非星号节点
                maxXMap.put(node.getId(), node);
                continue;
            }
            // maxXMap不存在该下标
            if (!maxXMap.containsKey(yIndex)) {
                maxXMap.put(yIndex, node);
            } else {
                VNodesVo vNodesVo = maxXMap.get(yIndex);
                List<Map<String, VNodesVo>> obj = new ArrayList<>();
                if (Integer.parseInt(xCandidate) > Integer.parseInt(maxXMap.get(yIndex).getId().split("_")[3])) {
                    map = new HashMap<>();
                    map.put("0", vNodesVo); //被覆盖对象 k-覆盖标志_坐标
                    map.put("1", node); //保留对象
                    maxXMap.put(yIndex, node);
                } else {
                    map.put("0", node); //被覆盖对象 k-覆盖标志_坐标
                    map.put("1", vNodesVo); //保留对象
                    maxXMap.put(yIndex, vNodesVo);
                }
                obj.add(map);
                delNodes.add(obj);
            }
        }

        //处理线路
        for (List<Map<String, VNodesVo>> nodeList : delNodes) {
            final String[] parentId = {null};//前节点
            final String[] targetId = {null};//后节点
            final String[] targetIp = {null};//后节点
            final String[] maxId = {null};//节后节点id
            String preTarget = null;
            String preTargetIp = null;
            String postPreParentId = null;
            for (Map<String, VNodesVo> nodeMap : nodeList) {
                VNodesVo vNodesVo = nodeMap.get("0"); //被覆盖对象
                VNodesVo vNodesVo2 = nodeMap.get("1"); // 保留对象
                // 将被覆盖对象对应的线路更改，为：找到被覆盖对象的下一个节点 对应的前节点，此节点与被覆盖对象的前节点连接
                String id = vNodesVo.getId();
                String[] splitStrs = id.split("_");
                // fixed:注意：parts.length 等于 5 这种情况，针对于 nat 的IP地址
                String substring = "";
                if (splitStrs.length >= 5) {
                    substring = splitStrs[4] + "_" + splitStrs[5];
                } else {
                    substring = splitStrs[3] + "_" + splitStrs[4];
                }
                // 匹配线路
                List<VNodeRouteVo> obj2 = new ArrayList<>();
                // 通过节点substring的路径号_下标和线路route的id对比，找到需要修改的线路
                for (VNodeRouteVo route : routes) {
                    String id1 = route.getId();
                    String substring1 = id1.split("_")[0] + "_" + id1.split("_")[1];
                    if (substring.equals(substring1)) {
                        obj2.add(route);
                    }
                }
                // 通过活跃路径找到前节点parentId和后节点targetId，
                // 因为存在连续星号被覆盖的情况，
                //找到getId().split("_")[2]最小值对应的VNodeRouteVo对象，为第一个被覆盖星号节点，再找到对应的线段，该线段的parentId即为需要更新的前线段
                Optional<VNodeRouteVo> minObjectOptional2 = obj2.stream()
                        .min(Comparator.comparingInt(vo -> {
                            try {
                                return Integer.parseInt(vo.getId().split("_")[2]);
                            } catch (Exception e) {
                                return Integer.MIN_VALUE;
                            }
                        }));
                minObjectOptional2.ifPresent(minObject -> {
                    parentId[0] = minObject.getParentId();
                });
                // 找到getId().split("_")[2]最大值对应的VNodeRouteVo对象，为最后一个被覆盖星号节点，
                // 再找到对应的线段，通过该线段的targetId找到相同活跃路径相同的targetId的线段，
                // 此线段的source为新线段的target，
                // 活跃路径 ->
                // 非活跃路径 -> targetId相同为需要处理的后线段
                Optional<VNodeRouteVo> maxObjectOptional2 = obj2.stream()
                        .max(Comparator.comparingInt(vo -> {
                            try {
                                return Integer.parseInt(vo.getId().split("_")[2]);
                            } catch (Exception e) {
                                return Integer.MIN_VALUE;
                            }
                        }));
                maxObjectOptional2.ifPresent(maxObject -> {
                    targetId[0] = maxObject.getTarget();
                    targetIp[0] = maxObject.getTargetIp();
                    maxId[0] = maxObject.getId();
                });
                for (VNodeRouteVo route : routes) {
                    String[] sourceParts = route.getSource().split("_");
                    if (sourceParts.length > 3 && "1".equals(sourceParts[3]) && route.getTarget().equals(targetId[0])) {
                        preTargetIp = route.getSourceIp();
                        preTarget = route.getSource();
                    }
                    if (vNodesVo2.getId().equals(route.getSource())) {
                        postPreParentId = route.getId();
                    }
                }
                // 拿到覆盖节点
                String targetSource = null;
                for (VNodeRouteVo route : routes) {
                    if (route.getSource().equals(vNodesVo2.getId())) {
                        postPreParentId = route.getId();
                        targetSource = route.getSource();
                    }
                }
                // 被覆盖节点线路id=线路id时，该线路为需要更新的后线路
                for (VNodeRouteVo route : routes) {
                    if (route.getId().equals(maxId[0])) {
                        route.setParentId(postPreParentId);
                        route.setTarget(targetId[0]);
                        route.setTargetIp(targetIp[0]);
                        route.setSource(targetSource);
                        route.setActive(false);// 活跃标志，用于线路颜色
                    }
                }
                //修改前节点信息(只修改非活跃路径的节点)
                for (VNodeRouteVo route : routes) {
                    if (route.getId().equals(parentId[0]) && parentId[0].split("_")[0].equals("0")) {
                        route.setTargetIp(preTargetIp);
                        route.setTarget(preTarget);
                        route.setActive(false);// 活跃标志，用于线路颜色
                    }
                }
            }
        }

        // 处理routes，星号合并后活跃和非活跃路径同时出现事，剔除非活跃路径
        // 使用Map来跟踪每个唯一键（target+preIp+parentId）对应的路线，优先放置active为null的路线
        Map<String, VNodeRouteVo> uniqueRoutes = new HashMap<>();

        for (VNodeRouteVo route : routes) {
            String key = route.getTarget() + "_" + route.getPreIp() + "_" + route.getParentId();
            // 如果当前路线的active为null或者映射中还没有此键，则尝试添加
            if (route.getActive() == null || !uniqueRoutes.containsKey(key)) {
                uniqueRoutes.put(key, route);
            }
        }
        routes.clear();
        routes.addAll(uniqueRoutes.values());
        uniqueRoutes = new HashMap<>();
        for (VNodeRouteVo route : routes) {
            String key = route.getTarget() + "_" + route.getSource();
            // 如果当前路线的active为null或者映射中还没有此键，则尝试添加
            if (route.getActive() == null || !uniqueRoutes.containsKey(key)) {
                uniqueRoutes.put(key, route);
            }
        }
        routes.clear();
        routes.addAll(uniqueRoutes.values());
        return new ArrayList<>(maxXMap.values());
    }

    private static List<VNodeRouteVo> filterRelatedRoutes(List<VNodesVo> updatedNodes, List<VNodeRouteVo> routes) {
        Set<String> keptNodeYIndices = updatedNodes.stream()
                .map(node -> node.getId().split("_")[3])
                .collect(Collectors.toSet());

        return routes.stream()
                .filter(route -> keptNodeYIndices.contains(route.getId().split("_")[1]))
                .collect(Collectors.toList());
    }

    /**
     * 处理获取设备类型
     *
     * @param orgIds
     * @return
     */
    private Map<String, Integer> handleDeviceTypeMap(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        List<Device> allDevice = faultMapper.finAllDeviceByOrgIds(orgIds);
        if (!CollectionUtils.isEmpty(allDevice)) {
//            deviceTypeMap = allDevice.stream().collect(Collectors.toMap(Device::getDeviceIp, Device::getDeviceType));
            for (Device device : allDevice) {
                deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
            }
            List<Integer> devIds = allDevice.stream().map(d -> d.getId()).collect(Collectors.toList());
            List<Device> snmpDevPortVos = faultMapper.finAllDeviceByDevIds(devIds);
            if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                for (Device device : snmpDevPortVos) {
                    if (null == deviceTypeMap.get(device.getDeviceIp())) {
                        deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                    }
                }
            }
        }
        return deviceTypeMap;
    }


    /**
     * 处理图标展示类型
     *
     * @param taskDestTypeMap
     * @param vNodesVos1
     */
    private void handleIconShowType(Map<Integer, Integer> taskDestTypeMap, List<VNodesVo> vNodesVos1, Map<String, Integer> deviceTypeMap) {
        if (!CollectionUtils.isEmpty(vNodesVos1)) {
            for (VNodesVo vNodesVo : vNodesVos1) {
                if (null != deviceTypeMap.get(vNodesVo.getValue())) {
                    vNodesVo.setInconDeviceType(deviceTypeMap.get(vNodesVo.getValue()));
                }
            }
            VNodesVo vNodesVo = getMaxLocation(vNodesVos1);
            if (null != vNodesVo) {
                for (Integer linkId : vNodesVo.getLinkIds()) {
                    if (null != taskDestTypeMap.get(linkId)) {
                        vNodesVo.setInconDeviceType(taskDestTypeMap.get(linkId));//展示节点设备类型图标
                    }
                }
            }
        }
    }

    public VNodesVo getMaxLocation(List<VNodesVo> nodes) {
        return nodes.stream().max((node1, node2) -> Math.max(node1.getLocX().intValue(), node1.getLocY().intValue()) - Math.max(node2.getLocX().intValue(), node2.getLocY().intValue())).orElse(null);
    }


    // 处理节点别名
    private String dealNodeAlias(String ip, String currUid, Map<String, VPathTopoInterfaceVo> interfaceVoHashMap, List<Integer> orgIds, Integer linkId) {
        String destName = faultMapper.getDestName(ip, orgIds);
        if (StringUtils.isNotBlank(destName)) {
            return destName;
        } else {
            String devName = faultMapper.getDevName(ip, orgIds);
            if (StringUtils.isNotBlank(devName)) {
                return devName;
            } else {
                VPathTopoInterfaceVo interfaceVo = interfaceVoHashMap.get(currUid);
                if (Objects.nonNull(interfaceVo)) {
                    return interfaceVo.getDeviceName();
                }
                return null;
            }
        }
    }

    public String setNodeAlias(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        // 处理重复节点的拼接问题
        if (StringUtils.isNotBlank(ip) && ip.contains(ROUTING_FLUCTUATION_KEY)) {
            ip = ip.split(ROUTING_FLUCTUATION_KEY)[0];
        }
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = trendRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }


    /***
     * 查询虚拟节点
     */
    public NodeIpDeviceName queryVirtualNode(Integer linkId, String ip, List<Integer> orgIds) {
        VirtualHostNodeQuery query = new VirtualHostNodeQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIps(Lists.newArrayList(ip));
        return trendRestTemplateAware.postVirtualNode(query);
    }

    @Override
    public List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, List<Integer> faults, int state) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        LocalDateTime now = LocalDateTime.now();
        String startTime = null;
        String endTime = null;
        List<Integer> dataSources = Lists.newArrayList();
        // 有告警产生时，及时弹窗提醒, 暂时写成1小时吧 ，不然一开始不知道查询好久的数据
        if (state == FIGURE_1) {
            dataSources.add(TypeEnum.TYPE0.code());
            dataSources.add(TypeEnum.TYPE1.code());
            if (brominId == null) {
                startTime = now.minusHours(1).format(df);
                endTime = now.format(df);
            }
        } else if (state == FIGURE_2) {
            dataSources.add(TypeEnum.TYPE0.code());
            dataSources.add(TypeEnum.TYPE1.code());
            if (degminId == null) {
                startTime = now.minusHours(1).format(df);
                endTime = now.format(df);
            }
        } else if (state == FIGURE_3) {
            if (id == null) {
                startTime = now.minusHours(1).format(df);
                endTime = now.format(df);
            }
        }
        Long startTimeStamp = null;
        Long endTimeStamp = null;
        if (StringUtils.isNotBlank(startTime)) {
            startTimeStamp = DateUtil.dateToStampTwo(startTime);
        }
        if (StringUtils.isNotBlank(endTime)) {
            endTimeStamp = DateUtil.dateToStampTwo(endTime);
        }
        return engineAlarmServer.getAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults , dataSources);
//        return faultMapper.getAlarmPro(userId, orgIds, id, brominId, degminId, startTimeStamp, endTimeStamp, faults);
    }

    @Override
    public List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, List<Integer> faults) {
        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
        LocalDateTime now = LocalDateTime.now();
        String startTime = now.minusMinutes(1).format(df);
        String endTime = now.format(df);
        Long startTimeStamp = null;
        Long endTimeStamp = null;
        if (StringUtils.isNotBlank(startTime)) {
            startTimeStamp = DateUtil.dateToStampTwo(startTime);
        }
        if (StringUtils.isNotBlank(endTime)) {
            endTimeStamp = DateUtil.dateToStampTwo(endTime);
        }
        return engineAlarmServer.getAlarmPro(userId, orgIds, null, null, null, startTimeStamp, endTimeStamp, faults , null);
//        return faultMapper.getAlarmPro(userId, orgIds, null, null, null, startTimeStamp, endTimeStamp, faults);
    }


    private void getStarMap() {
        if (starMap == null) {
            starMap = new HashMap<>(32);
        }
        if (starMap.size() == 0) {
            for (int i = 1; i < FIGURE_31; i++) {
                HashMap<Integer, String> map = new HashMap<>(12);
                for (int j = 0; j < i; j++) {
                    map.put(j + 1, i + "_" + j);
                    starMap.put(i, map);
                }

            }
        }
    }

    public List<VNodesVo> removeNode(List<VNodesVo> nodesVos) {
        Set<VNodesVo> set = new TreeSet<VNodesVo>(new Comparator<VNodesVo>() {
            @Override
            public int compare(VNodesVo o1, VNodesVo o2) {
                String s1 = o1.getId().concat(o1.getValue());
                String s2 = o2.getId().concat(o2.getValue());
                return s1.compareTo(s2);

            }
        });

        set.addAll(nodesVos);
        return new ArrayList<>(set);
    }

    //    获取头并开始递归赋值xy -- 20210916调整算法-py
    private List<VNodesVo> findTopoXY(List<VNodesVo> nodeList, List<LinkRoutePath> linkRoutePath) throws IOException, ClassNotFoundException {


        List<String> tz = new LinkedList<>();
        List<String> proip = new LinkedList<>();
        String arrs = null;
        //获取探针
        for (int i = 0; i < linkRoutePath.size(); i++) {
            if (linkRoutePath.get(i).getRoutePath() == null) {
                continue;
            }
            String[] ar = linkRoutePath.get(i).getRoutePath().split(",");
            List<String> lis1 = new ArrayList<>();
            for (int j = 0; j < ar.length; j++) {
                if ("*".equals(ar[j]) || !lis1.contains(ar[j])) {
                    lis1.add(ar[j]);
                }
            }
            linkRoutePath.get(i).setRoutePath(String.join(",", lis1));
            if (ar[0] != null && !tz.contains(ar[0])) {
                tz.add(ar[0]);
                proip.add(linkRoutePath.get(i).getProbeIp());
            }
            if (arrs != null) {
                arrs += ("," + linkRoutePath.get(i).getLinkId());
            } else {
                arrs = linkRoutePath.get(i).getLinkId() + "";
            }
        }
//        System.out.println("================="+arrs);
        //获取每个探针下的点位xy轴
        Integer maxh1 = 0;
        for (int i = 0; i < tz.size(); i++) {
            List<LinkedHashMap<String, Object>> dfRoute = new ArrayList<>();
            for (int j = 0; j < linkRoutePath.size(); j++) {
                if (linkRoutePath.get(j).getRoutePath() == null) {
                    continue;
                }
                String[] arr = linkRoutePath.get(j).getRoutePath().split(",");
                if (tz.get(i).equals(arr[0])) {
                    LinkedHashMap<String, Object> map1 = new LinkedHashMap<>();
                    map1.put("routePath", linkRoutePath.get(j).getRoutePath());
                    map1.put("id", linkRoutePath.get(j).getLinkId());
                    map1.put("displayId", linkRoutePath.get(j).getProbeIp());
                    dfRoute.add(map1);
                }
            }
            Map<String, Object> res = TopoNodeUtil.findTopoXY(dfRoute, tz.get(i));
            Map<String, TopoNode> tree = (Map<String, TopoNode>) res.get("tree");
            String probe = proip.get(i);
//            log.info("============================================");
//            log.info(tree.toString());
            Integer maxh2 = 0;
            List<TopoNode> nodex = new ArrayList<>();
            List<TopoNode> nodey = new ArrayList<>();
            for (String k : tree.keySet()) {
                for (int j = 0; j < nodeList.size(); j++) {
                    if (tree.get(k).getNodeId().equals(nodeList.get(j).getNodeId())) {
                        if (!probe.equals(nodeList.get(j).getProbeIp())) {
                            continue;
                        }
                        Integer xx = tree.get(k).getX() == null ? 0 : Math.abs(tree.get(k).getX());
                        Integer yy = tree.get(k).getY() == null ? 0 : Math.abs(tree.get(k).getY());
                        if (tree.get(k).getX() == null) {
                            nodex.add(tree.get(k));
                        }
                        if (tree.get(k).getY() == null) {
                            nodey.add(tree.get(k));
                        }
                        Integer xxx = (150 + (xx * 150));
                        Integer yyy = (150 + (yy * 150));
                        if (yyy > maxh2) {
                            maxh2 = yyy;
                        }
                        nodeList.get(j).setLocX(Double.parseDouble(xxx + ""));
                        nodeList.get(j).setLocY(Double.parseDouble(yyy + ""));
                    }
                }
            }
            if (maxh2 > maxh1) {
                maxh1 = maxh2;
            }
        }
        for (int j = 0; j < nodeList.size(); j++) {
            if (nodeList.get(j).getOrgId() == 1) {
                nodeList.get(j).setType(1);
            } else {
                nodeList.get(j).setType(0);
            }
        }
        return nodeList;
    }

    private String getDeviceName(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = trendRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }


}
