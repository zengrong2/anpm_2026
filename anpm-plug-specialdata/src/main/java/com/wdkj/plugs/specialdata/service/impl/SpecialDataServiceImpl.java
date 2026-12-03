package com.wdkj.plugs.specialdata.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.vo.OrgVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.specialdata.dao.ISpecialDataDao;
import com.wdkj.plugs.specialdata.dao.ISpecialOperatorMessageMapper;
import com.wdkj.plugs.specialdata.dao.SpecialMatchFlowInfoMapper;
import com.wdkj.plugs.specialdata.service.ISpecialDataService;
import com.wdkj.plugs.specialdata.service.ISpecialOperatorMessageService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.ResourceUtils;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class SpecialDataServiceImpl implements ISpecialDataService {
    private static Logger logger = LoggerFactory.getLogger(SpecialDataServiceImpl.class);
    @Autowired
    private ISpecialDataDao specialDataMapper;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private RestTemplate restTemplate;
    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;

    @Autowired
    private LocaleMessage lm;
    private static LocaleMessage localeMessage;

    @Resource
    private ILanguageConfigService languageConfigService;

    @Resource
    private ISpecialDataService specialDataService;

    @Autowired
    private SpecialDataDeleteEventServerImpl specialDataDeleteEventServer;


    @PostConstruct
    public void init() {
        localeMessage = this.lm;
    }

    @Resource
    private InternationalizationControlService internationalizationControlService;

    private static final Pattern P3 = Pattern.compile("\\s*|\t|\r|\n");

    @Autowired
    private ISpecialOperatorMessageService operatorMessageService;

    @Autowired
    private ISpecialOperatorMessageMapper operatorMessageMapper;

    @Autowired
    private SpecialMatchFlowInfoMapper specialMatchFlowInfoMapper;

    public static String replaceBlank(String str) {
        String dest = str;
        if (str != null) {
//            Matcher m = P3.matcher(str);
//            dest = m.replaceAll("");
        }
        return dest;
    }

    public Map<String, Integer> getOperator2CodeMap() {
        Map<String, Integer> map = new HashMap<>(12);

        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                String value = dataTable.getValue();
                if (org.apache.commons.lang3.StringUtils.isNotBlank(value)) {
                    map.put(dataTable.getLable(), Integer.valueOf(dataTable.getValue()));
                }
            }
        }
        return map;
    }


    @Override
    public List<SpecialData> data(User user) {
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        List<SpecialData> data = specialDataMapper.data(orgIds);
        data.forEach(specialData -> {
            // 转换成前端显示的show
            specialData.copyAttribute();
        });
        return data;
    }

    @Override
    public PageList<SpecialData> list(User user, SpecialDataQuery specialDataQuery, Integer pageNo,
                                      Integer pageSize) {
        if (specialDataQuery.getOrgId() != null) {
            specialDataQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specialDataQuery.getOrgId(), user));
        }

        if (!CollectionUtils.isEmpty(specialDataQuery.getGroupIds())) {
            List<Integer> specialIds = specialDataMapper.selectSpecialIdByGroupIds(specialDataQuery.getGroupIds());
            if (CollectionUtils.isEmpty(specialIds)) {
                specialDataQuery.setSpecialIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                specialDataQuery.setSpecialIds(specialIds);
            }
        }
        specialDataQuery.setFieldName(getOrderFieldName(specialDataQuery));
        specialDataQuery.setOrderBy(getOrderByAscOrDesc(specialDataQuery.getOrderBy()));

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<SpecialData> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = specialDataMapper.queryByPage(null, null, specialDataQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = specialDataMapper.queryByPage(user.getOrg().getChildrenIds(), null, specialDataQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = specialDataMapper.queryByPage(user.getOrg().getChildrenIds(), null, specialDataQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = specialDataMapper.queryByPage(null, user.getId(), specialDataQuery, pageBounds);
            }
        }
        List<Integer> specialIds = pageList.stream().map(SpecialData::getId).distinct().collect(Collectors.toList());

        Map<Integer, SpecialMatchFlow> specialMatchFlowDataCacheMap = new LinkedHashMap<>();
        Map<Integer, String> orgNameMap = new LinkedHashMap<>();
        List<SpecialMatchFlow> matchFlows = specialMatchFlowInfoMapper.batchQuerySpecialMatchFlow(specialIds);
        if (!CollectionUtils.isEmpty(matchFlows)) {
            for (SpecialMatchFlow matchFlow : matchFlows) {
                specialMatchFlowDataCacheMap.put(matchFlow.getSpecialId(), matchFlow);
            }
        }
        List<SpecialTaskGroupPo> groupList = specialDataMapper.selectGroupAll();
        if (CollectionUtils.isEmpty(groupList)) {
            groupList = new ArrayList<>();
        }
        //组织机构名称
        if (CollectionUtils.isEmpty(orgNameMap)) {
            List<Integer> orgIds = pageList.stream().filter(conf -> null != conf.getOrgId()).map(SpecialData::getOrgId).distinct().collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(orgIds)) {
                List<OrgVo> orgVos = specialDataMapper.findSysOrgByOrgIds(orgIds);
                if (!CollectionUtils.isEmpty(orgVos)) {
                    orgNameMap = orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
                }
            }
        }
        for (SpecialData specialData : pageList) {
            // 转换成前端显示的show
            specialData.copyAttribute();
            specialData.setOrgName(orgNameMap.getOrDefault(specialData.getOrgId(), null));
            specialData.setDownstreamBandwidth(DataUnitUtils.conversionBandwidthUnit(specialData.getDownstreamBandwidth()));
            specialData.setUpstreamBandwidth(DataUnitUtils.conversionBandwidthUnit(specialData.getUpstreamBandwidth()));
            SpecialMatchFlow specialMatchFlow = specialMatchFlowDataCacheMap.get(specialData.getId());
            if (Objects.nonNull(specialMatchFlow)) {
                specialData.setMatchingType(specialMatchFlow.getMatchingType());
                specialData.setFlowDeviceId(specialMatchFlow.getDevId());
                specialData.setFlowInterfaceId(specialMatchFlow.getInterfaceId());
            }

            List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialData.getId())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialData.setGroupIds(groupIds);
                specialData.setGroupNames(groupName);
            }

            //赋值运行状态
            if (Objects.isNull(specialData.getRunState())) {
                if (specialData.getState() != 1) {
                    specialData.setRunState(StatusEnum.STATUS4.code());
                } else {
                    specialData.setRunState(StatusEnum.STATUS1.code());
                }
            }
        }
        return pageList;
    }


    @Override
    public PageList<SpecialData> listTemp(User user, SpecialDataQuery specialDataQuery, Integer pageNo, Integer pageSize) {
        if (specialDataQuery.getOrgId() != null) {
            specialDataQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specialDataQuery.getOrgId(), user));
        }

        if (!CollectionUtils.isEmpty(specialDataQuery.getGroupIds())) {
            List<Integer> specialIds = specialDataMapper.selectSpecialIdByGroupIds(specialDataQuery.getGroupIds());
            if (CollectionUtils.isEmpty(specialIds)) {
                specialDataQuery.setSpecialIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
            } else {
                specialDataQuery.setSpecialIds(specialIds);
            }
        }
        specialDataQuery.setFieldName(getOrderFieldName(specialDataQuery));
        specialDataQuery.setOrderBy(getOrderByAscOrDesc(specialDataQuery.getOrderBy()));
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 异步执行
        //查询专线信息
        CompletableFuture<PageList<SpecialData>> pageListFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            PageList<SpecialData> pageList = null;
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                pageList = specialDataMapper.queryByPage(null, null, specialDataQuery, pageBounds);
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange) {
                    pageList = specialDataMapper.queryByPage(user.getOrg().getChildrenIds(), null, specialDataQuery, pageBounds);
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    pageList = specialDataMapper.queryByPage(user.getOrg().getChildrenIds(), null, specialDataQuery, pageBounds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    pageList = specialDataMapper.queryByPage(null, user.getId(), specialDataQuery, pageBounds);
                }
            }
            logger.info("专线列表查询耗时=" + (System.currentTimeMillis() - start));
            return pageList;
        });
        //异步查询分组信息
        CompletableFuture<Map<Integer, List<SpecialTaskGroupPo>>> groupTaskMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<SpecialTaskGroupPo> groupListData = specialDataMapper.selectGroupAll();
            logger.info("分组信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(groupListData)) {
                return groupListData.stream().filter(group -> null != group.getTaskId()).collect(Collectors.groupingBy(SpecialTaskGroupPo::getTaskId, LinkedHashMap::new, Collectors.toList()));
            }
            return new LinkedHashMap<Integer, List<SpecialTaskGroupPo>>();
        });
        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<OrgVo> orgVos = specialDataMapper.findSysOrgByOrgIds(null);
            logger.info("组织信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(orgVos)) {
                return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
            }
            return new LinkedHashMap<Integer, String>();
        });

        //异步查询组织信息
        CompletableFuture<Map<Integer, SpecialMatchFlow>> specialMatchFlowDataMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, SpecialMatchFlow> specialMatchFlowDataCacheMap = new HashMap<>();
            List<SpecialMatchFlow> matchFlows = specialMatchFlowInfoMapper.batchQuerySpecialMatchFlow(null);
            logger.info("batchQuerySpecialMatchFlow -- 查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(matchFlows)) {
                for (SpecialMatchFlow matchFlow : matchFlows) {
                    specialMatchFlowDataCacheMap.put(matchFlow.getSpecialId(), matchFlow);
                }
            }
            return specialMatchFlowDataCacheMap;
        });

        // 等待两个查询完成
        CompletableFuture.allOf(pageListFuture, groupTaskMapFuture, orgMapFuture, specialMatchFlowDataMapFuture).join();
        PageList<SpecialData> pageList;
        Map<Integer, List<SpecialTaskGroupPo>> groupTaskMap;
        Map<Integer, String> orgNameMap;
        Map<Integer, SpecialMatchFlow> specialMatchFlowDataCacheMap;
        try {
            pageList = pageListFuture.get();
            groupTaskMap = groupTaskMapFuture.get();
            orgNameMap = orgMapFuture.get();
            specialMatchFlowDataCacheMap = specialMatchFlowDataMapFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        for (SpecialData specialData : pageList) {
            // 转换成前端显示的show
            specialData.copyAttribute();
            //处理获取组织
            specialData.setOrgName(orgNameMap.getOrDefault(specialData.getOrgId(), ""));
            //处理获取匹配设备流量
            SpecialMatchFlow specialMatchFlow = specialMatchFlowDataCacheMap.get(specialData.getId());
            if (Objects.nonNull(specialMatchFlow)) {
                specialData.setMatchingType(specialMatchFlow.getMatchingType());
                specialData.setFlowDeviceId(specialMatchFlow.getDevId());
                specialData.setFlowInterfaceId(specialMatchFlow.getInterfaceId());
            }
            //处理获取分组
            List<SpecialTaskGroupPo> groupInfosMap = groupTaskMap.get(specialData.getId());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialData.setGroupIds(groupIds);
                specialData.setGroupNames(groupName);
            }
            //赋值运行状态
            if (Objects.isNull(specialData.getRunState())) {
                if (specialData.getState() != 1) {
                    specialData.setRunState(StatusEnum.STATUS4.code());
                } else {
                    specialData.setRunState(StatusEnum.STATUS1.code());
                }
            }
        }
        return pageList;

    }

    private String getOrderByAscOrDesc(String orderBy) {
        String order = "desc";
        if (StringUtils.isBlank(orderBy)) {
            return order;
        }
        if (STRING_1.equals(orderBy)) {
            order = "asc";
        } else {
            order = "desc";
        }
        return order;
    }


    private String getOrderFieldName(SpecialDataQuery query) {
        String fieldName = query.getFieldName();
        String orderFieldName = "sd.create_time";
        if (StringUtils.isBlank(fieldName)) {
            return orderFieldName;
        }
        switch (fieldName) {
            case "specialAIp":
                orderFieldName = "sd.special_a_ip";
                break;
            case "specialZIp":
                orderFieldName = "sd.special_z_ip";
                break;
            case "upstreamBandwidth":
                query.setUpstreamBandwidthSort(1);
                orderFieldName = "upstream_bandwidth_sort";
                break;
            case "downstreamBandwidth":
                query.setDownstreamBandwidthSort(1);
                orderFieldName = "downstream_bandwidth_sort";
                break;
            default:
                orderFieldName = "sd.create_time";
        }
        return orderFieldName;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void save(SpecialData specialData, SpecialData reserveSpecial) {
        if (StringUtils.isEmpty(specialData.getSpecialNum())) {
            String specialNum = this.createSpecialNum();
            specialData.setSpecialNum(specialNum);
        }
        specialData.setState(0);
        specialData.setSpecialNum2(specialData.getSpecialNum());
        specialData.setCreateTime(new Date());
        specialData.setUpdateTime(new Date());
        specialData.setDeleteFlag(0);
        if (specialData.getAddAreasState()) {
            //设置经纬度
            if (!internationalizationControlService.isShieldAreas()) {
                specialData = getLongLatValue(specialData);
            }
        }
        specialDataMapper.insert(specialData);
        if (reserveSpecial != null) {
            reserveSpecial.setReserveSpecialNum(specialData.getSpecialNum());
            specialDataMapper.updateReserverSpecialBy(reserveSpecial);
        }
        // 保存分组
        specialDataService.saveGroup(specialData);
        // excel 导入的数据 ，是没有流量标识的。
        if (!specialData.getExcelExportState()) {
            specialDataService.updateSpecialMatchFlowData(specialData);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(SpecialData specialData, SpecialData reserveSpecial) {
        /*if (StringUtils.isEmpty(specialData.getSpecialNum())) {
            String specialNum = this.createSpecialNum();
            specialData.setSpecialNum(specialNum);
        }
        specialData.setSpecialNum2(specialData.getSpecialNum());*/
        specialData.setUpdateTime(new Date());
        if (specialData.getAddAreasState()) {
            //设置经纬度
            if (!internationalizationControlService.isShieldAreas()) {
                specialData = getLongLatValue(specialData);
            }
        }
        specialDataMapper.importUpdate(specialData);
        if (StringUtils.isNotBlank(specialData.getBeforeReserveSpecialNum())) {
            specialDataMapper.updateSpecialByReserveSpecialNum(specialData.getBeforeReserveSpecialNum());
        }
        if (reserveSpecial != null) {
            reserveSpecial.setReserveSpecialNum(specialData.getSpecialNum());
            specialDataMapper.updateReserverSpecialBy(reserveSpecial);
        } else {
            SpecialData updateReserveSpecial = new SpecialData();
            updateReserveSpecial.setId(specialData.getId());
            updateReserveSpecial.setReserveSpecialNum("");
            updateReserveSpecial.setEquipmentRelat(4);
            specialDataMapper.updateReserverSpecialBy(updateReserveSpecial);
        }
        // 删除之前分组再保存分组
        specialDataMapper.deleteSpecialGroup(Lists.newArrayList(specialData.getId()));
        specialDataService.saveGroup(specialData);

    }


    //设置经纬度
    public SpecialData getLongLatValue(SpecialData specialData) {
        String aLongLatValue = "";
        String zLongLatValue = "";
        //设置A端区域的经纬度
        if (StringUtils.isNotEmpty(specialData.getAreaA())) {
            AreaPo areaPo = specialDataMapper.getByAreaId(specialData.getAreaA());
            if (areaPo != null) {
                aLongLatValue = areaPo.getLongitude() + "-" + areaPo.getLatitude();
            }
        } else {
            if (StringUtils.isNotEmpty(specialData.getCityA())) {
                CityPo city = specialDataMapper.getByCityId(specialData.getCityA());
                if (city != null) {
                    aLongLatValue = city.getLongitude() + "-" + city.getLatitude();
                }

            } else {
                ProvincePo provice = specialDataMapper.getByProvinceId(specialData.getProvinceA());
                if (provice != null) {
                    aLongLatValue = provice.getLongitude() + "-" + provice.getLatitude();
                }
            }
        }


        //设置Z端区域的经纬度
        if (StringUtils.isNotEmpty(specialData.getAreaZ())) {
            AreaPo areaPo = specialDataMapper.getByAreaId(specialData.getAreaZ());
            if (areaPo != null) {
                zLongLatValue = areaPo.getLongitude() + "-" + areaPo.getLatitude();
            }
        } else {
            if (StringUtils.isNotEmpty(specialData.getCityZ())) {
                CityPo city = specialDataMapper.getByCityId(specialData.getCityZ());
                if (city != null) {
                    zLongLatValue = city.getLongitude() + "-" + city.getLatitude();
                }
            } else {
                ProvincePo provice = specialDataMapper.getByProvinceId(specialData.getProvinceZ());
                if (provice != null) {
                    zLongLatValue = provice.getLongitude() + "-" + provice.getLatitude();
                }
            }
        }

        specialData.setaLongLatValue(aLongLatValue);
        specialData.setzLongLatValue(zLongLatValue);
        return specialData;
    }

    @Override
    public Integer getSnmpEventId(String taskNum) {
        return specialDataMapper.getSnmpEventId(taskNum);
    }

    @Override
    public void saveSwitchover(SpecialDataSwitchover switchover) {
//        specialDataMapper.saveSwitchover(switchover);
    }

    @Override
    public Integer getProbeEventId(String taskNum) {
        return specialDataMapper.getProbeEventId(taskNum);
    }

    @Override
    public List<Integer> getOrgIdList(Integer parentId) {

        List<Org> orgList = orgQueryService.queryChildrenOrgById(parentId);
        List<Integer> idList = orgList.stream().map(Org::getId).collect(Collectors.toList());
        idList.add(parentId);
        return idList;
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(SpecialData specialData, HttpServletRequest request, List<SpecialData> reserveSpecials, SpecialData bean, Integer type) {
        specialData.setUpdateTime(new Date());
        //设置经纬度
        if (!internationalizationControlService.isShieldAreas()) {
            specialData = getLongLatValue(specialData);
        }
        SpecialData sd = specialDataMapper.selectByPrimaryKey(specialData.getId());
        specialDataMapper.updateSpecialNum(sd.getSpecialNum(), specialData.getSpecialNum());

        //设置状态
        if (specialData.getSnmpRepeatId() != null && specialData.getSnmpRepeatId() > 0) {
            // 判断中继是否linkId是否修改
//            Integer routeId = specialDataMapper.querySnmpRouteId(specialData.getSnmpRepeatId());
            SpecialAssociationPo associationPo = specialDataMapper.querySnmpRouteId(specialData.getSnmpRepeatId());
            if (Objects.nonNull(associationPo)) {
                specialData.setBizLinkId(associationPo.getRouteId());
                specialData.setSnmpRepeatCode(associationPo.getTaskCode());
            }
            String taskUrl = serviceUrl + "/rpmanger/getRepeatStateById";
            HttpHeaders httpHeaders = new HttpHeaders();
            httpHeaders.add("tokenId", request.getHeader("tokenId"));
            MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
            paramMap.add("id", specialData.getSnmpRepeatId());
            HttpEntity<MultiValueMap<String, Object>> httpEntity = new HttpEntity<>(paramMap, httpHeaders);
            ResponseEntity<Result> entity = restTemplate.postForEntity(taskUrl, httpEntity, Result.class);
            if (entity.getStatusCodeValue() == FIGURE_200) {
                Result result = entity.getBody();
                if (result.getCode() == MessageEnum.SUCCESS.code()) {
                    Object data = result.getData();
                    if (Objects.nonNull(data)) {
                        specialData.setState((int) data);
                    }
                }
            }
        } else if (specialData.getDialConfigId() != null && specialData.getDialConfigId() != 0) {
            // 判断中继是否linkId是否修改
//            Integer routeId = specialDataMapper.queryDialConfigRouteId(specialData.getDialConfigId());
            SpecialAssociationPo associationPo = specialDataMapper.queryDialConfigRouteId(specialData.getDialConfigId());
            if (Objects.nonNull(associationPo)) {
                specialData.setBizLinkId(associationPo.getRouteId());
                specialData.setDisplayId(associationPo.getTaskCode());
            }
            String functionName = "/probetask/queryTaskInfoByPo";
            RequestList reqlist = new RequestList();
            Integer[] idArray = new Integer[1];
            idArray[0] = specialData.getDialConfigId();
            reqlist.setIdList(idArray);
            String result = restTemplate.postForObject(serviceUrl + functionName, reqlist, String.class);
            JSONObject jsonObject = JSONObject.parseObject(result);
            if (jsonObject != null) {
                int code = (int) jsonObject.get("code");
                if (code == MessageEnum.SUCCESS.code()) {
                    String jsonObjString = jsonObject.getString("data");
                    List<SysDialConfig> sysDialConfigList = JSONArray.parseArray(jsonObjString, SysDialConfig.class);
                    if (!CollectionUtils.isEmpty(sysDialConfigList)) {
                        SysDialConfig sysDialConfig = sysDialConfigList.get(0);
                        int state = sysDialConfig.getStartState();
                        if (state == 0) {
                            specialData.setState(2);
                        }
                        if (state == 1) {
                            specialData.setState(1);
                        }
                    }
                }
            }
        }
        // 保存分组
        specialDataService.saveGroup(specialData);
        specialDataMapper.updateByPrimaryKeySelective(specialData);
        // 直接在仪表盘查询的时候，做处理就可以了
//        String name = specialDataMapper.queryDashboard(specialData.getId());
//        if (!ObjectUtils.isEmpty(name)) {
//            // 仪表盘存在该拨测任务，修改更新名称
//            String name1 = ObjectUtils.isEmpty(specialData.getName()) ? "--" : specialData.getName();
//            int endIndex = name.lastIndexOf("(");
//            if (endIndex != -1) {
//                String resultName = name.substring(endIndex);
//                resultName = name1 + resultName;
//                specialDataMapper.updateDashboard(resultName, specialData.getId());
//            }
//        }
        //需要同时删除special_match_flow流量设备对应关系
        if (type == 1) {
            specialDataMapper.deleteMatchFlow(Lists.newArrayList(specialData.getId()));
        }
        //修改设备端口流量关系
        specialDataService.updateSpecialMatchFlowData(specialData);
        //处理主备关系修改
        if (!CollectionUtils.isEmpty(reserveSpecials)) {
            for (SpecialData reserveSpecial : reserveSpecials) {
                if (reserveSpecial != null) {
                    reserveSpecial.setReserveSpecialNum(specialData.getSpecialNum());
                    specialDataMapper.updateReserverSpecialBy(reserveSpecial);
                    //以下逻辑主要是修改成其它主备关系时,原来的关联的专线主备关系设置成无，清空关联专线号
                    if (StringUtils.isNotBlank(bean.getReserveSpecialNum())) {
                        if (!specialData.getReserveSpecialNum().equals(bean.getReserveSpecialNum())) {
                            List<SpecialData> reserveSpecialList = specialDataMapper.getBySpecialNum(bean.getReserveSpecialNum());
                            if (reserveSpecialList.size() > 0) {
                                for (SpecialData s : reserveSpecialList) {
                                    s.setReserveSpecialNum(null);
                                    s.setEquipmentRelat(4);//无
                                    specialDataMapper.updateReserverSpecialBy(s);
                                }
                            /*SpecialData s = reserveSpecialList.get(0);
                            s.setReserveSpecialNum(null);
                            s.setEquipmentRelat(4);//无
                            specialDataMapper.updateReserverSpecialBy(s);*/
                            }

                        }
                    }
                }
            }
        } else {
            if (StringUtils.isNotEmpty(bean.getReserveSpecialNum())) {
                List<SpecialData> reserveSpecialList = specialDataMapper.getBySpecialNum(bean.getReserveSpecialNum());
                if (reserveSpecialList.size() > 0) {
                    for (SpecialData s : reserveSpecialList) {
                        s.setReserveSpecialNum(null);
                        s.setEquipmentRelat(4);//无
                        specialDataMapper.updateReserverSpecialBy(s);
                    }
                    /*SpecialData s = reserveSpecialList.get(0);
                    s.setReserveSpecialNum(null);
                    s.setEquipmentRelat(4);//无
                    specialDataMapper.updateReserverSpecialBy(s);*/
                }
            }
        }
    }

    /***
     * 更新 专线的流速信息数据
     */
    @Override
    public void updateSpecialMatchFlowData(SpecialData specialData) {

        if (Objects.isNull(specialData.getFlowDeviceId()) && Objects.isNull(specialData.getFlowInterfaceId())) {
            specialDataMapper.deleteMatchFlow(Lists.newArrayList(specialData.getId()));
        }

        if (Objects.nonNull(specialData.getFlowDeviceId()) && Objects.nonNull(specialData.getFlowInterfaceId())) {

            Device device = specialMatchFlowInfoMapper.queryDeviceInfo(specialData.getFlowDeviceId());
            if (Objects.isNull(device)) {
                throw new RuntimeException(localeMessage.getMessage("specialdata.DIHBD"));
            }

            DevPort devPort = specialMatchFlowInfoMapper.queryDevicePorts(specialData.getFlowInterfaceId());
            if (Objects.isNull(devPort)) {
                throw new RuntimeException(localeMessage.getMessage("specialdata.TIIHBD"));
            }

            SpecialMatchFlow matchFlow = new SpecialMatchFlow();
            matchFlow.setSpecialId(specialData.getId());
            matchFlow.setMatchingType(specialData.getMatchingType());
            matchFlow.setInterfaceId(specialData.getFlowInterfaceId());
            matchFlow.setDevId(specialData.getFlowDeviceId());
            matchFlow.setInterOrgId(device.getOrgId());
            matchFlow.setDevIp(device.getDeviceIp());
            String ifIp = devPort.getIfIp();
            if (StringUtils.isNotEmpty(ifIp)) {
                String[] ips = org.apache.commons.lang3.StringUtils.split(ifIp, SEMICOLON);
                if (ips != null && ips.length > 1) {
                    ifIp = ips[0];
                } else {
                    ifIp = devPort.getIfIp();
                }
            }
            matchFlow.setInterfaceIp(ifIp);

            SpecialMatchFlow specialMatchFlow = specialMatchFlowInfoMapper.querySpecialMatchFlow(specialData.getId());
            if (Objects.nonNull(specialMatchFlow)) {
                // 先删除
                specialDataMapper.deleteMatchFlow(Lists.newArrayList(specialData.getId()));
            }
            matchFlow.setCreateTime(new Date());
            specialMatchFlowInfoMapper.saveMatchFlow(Lists.newArrayList(matchFlow));
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveGroup(SpecialData specialData) {
        // 添加新分组
        List<String> groupNameAll = specialData.getGroupNameAll();
        if (!CollectionUtils.isEmpty(groupNameAll)) {
            List<Group> groups = specialDataService.saveGroup(Sets.newHashSet(groupNameAll), specialData.getCreatorId(), specialData.getOrgId());
            if (!CollectionUtils.isEmpty(groups)) {
                List<Integer> groupIds = specialData.getGroupIds();
                if (CollectionUtils.isEmpty(groupIds)) {
                    groupIds = new ArrayList<>(groups.size());
                }
                groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
                // 重新设置
                specialData.setGroupIds(groupIds);
            }
        }
        List<Integer> groupIds = specialData.getGroupIds();
        if (CollectionUtils.isEmpty(groupIds)) {
            specialDataMapper.deleteSpecialGroup(Lists.newArrayList(specialData.getId()));
            return;
        }
        // 去重操作
        groupIds = groupIds.stream().distinct().collect(Collectors.toList());
        // 先删除在保存
        specialDataMapper.deleteSpecialGroup(Lists.newArrayList(specialData.getId()));
        List<SpecialTaskGroupPo> specialTaskGroupPos = groupIds.stream().map(group -> {
            SpecialTaskGroupPo taskGroupPo = new SpecialTaskGroupPo();
            taskGroupPo.setGroupId(group);
            taskGroupPo.setTaskId(specialData.getId());
            taskGroupPo.setOrgId(specialData.getOrgId());
            return taskGroupPo;
        }).collect(Collectors.toList());

        specialDataMapper.batchInsert(specialTaskGroupPos);

    }

    @Override
    public SpecialData getSpecialDataById(Integer id) {
        return specialDataMapper.getSpecialDataById(id);
    }

    @Override
    public int querySpecialUnrecoveredEvent(Integer id) {
        return specialDataMapper.querySpecialUnrecoveredEvent(id);
    }

    @Override
    public Integer querySpecialAlarm(Integer id) {
        int result = specialDataMapper.querySpecialFlowAlarm(id);
        if (result <= 0) {
            result = specialDataMapper.querySpecialFlowHisAlarm(id);
        }
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public List<Group> saveGroup(Set<String> groupNameAll, Integer userId, Integer orgId) {
        if (CollectionUtils.isEmpty(groupNameAll)) {
            return Collections.EMPTY_LIST;
        }
        List<Group> groups = new ArrayList<>(groupNameAll.size());
        List<Group> newGroup = new ArrayList<>(groupNameAll.size());
        //
        // 判断是否存在了
        Map<String, Group> existsGroupMap = new HashMap<>(10);
        List<Group> allGroup = queryAllGroup(Lists.newArrayList(orgId));
        if (!CollectionUtils.isEmpty(allGroup)) {
            existsGroupMap = allGroup.stream().collect(Collectors.toMap(Group::getName, t -> t));
        }
        for (String groupName : groupNameAll) {
            Group group = existsGroupMap.get(groupName);
            if (Objects.isNull(group)) {
                group = new Group();
                group.setName(groupName);
                group.setDeleteFlag(0);
                group.setCreateTime(new Date());
                group.setCreatorId(userId);
                group.setUpdateTime(new Date());
                group.setOrgId(orgId);
                newGroup.add(group);
            } else {
                groups.add(group);
            }
        }
        if (!CollectionUtils.isEmpty(newGroup)) {
            for (Group group : newGroup) {
                specialDataMapper.insertGroup(group);
            }
            groups.addAll(newGroup);
        }
        return groups;
    }


    public List<Group> queryAllGroup(List<Integer> orgIds) {
        List<Group> groupList = specialDataMapper.queryAllGroup(orgIds);
        if (!CollectionUtils.isEmpty(groupList)) {
            groupList.forEach(group -> {
                String groupName = group.getName();
                String groupMessage = languageConfigService.getGroupMessage(group.getId(), LanguageUnits.getDefaultLocaleEnum());
                if (org.apache.commons.lang3.StringUtils.isNotBlank(groupMessage)) {
                    groupName = groupMessage;
                }
                group.setName(groupName);
            });
            return groupList;
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    public List<Group> selectGroupByOrgId(Integer orgId) {
        return specialDataMapper.selectGroupByOrgId(orgId);
    }

    @Override
    public List<Group> selectGroupByOrgIds(List<Integer> orgIds) {
        return specialDataMapper.selectGroupByOrgIds(orgIds);
    }

    private String createSpecialNum() {
        String num = "";
        try {
            // 生成随机数,防止数据ID重复
            num = "S" + System.nanoTime();
        } catch (Exception e) {
            logger.error("生成专线编号失败 error=> ", e);
        }
        return num;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String ids) {
        List<Integer> idArray = ListUtils.StringToList(ids);
        if (CollectionUtils.isEmpty(idArray)) {
            return;
        }
        specialDataMapper.deleteById(idArray);
        //任务id写入待清除任务clean_task_excute表中
        specialDataMapper.batchInsertCleanTaskExcute(idArray, new Date());
        /***
         *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
         *  具体的删除逻辑请参见类：
         *  @see SpecialDataDeleteEventServerImpl#handle(com.wdkj.plugs.specialdata.service.impl.SpecialDataDeleteEventServerImpl.SpecialDataDeleteEvent)
         */
        specialDataDeleteEventServer.delete(idArray);
    }

    @Override
    public List<SpecialData> getSpecialData(String specialZIp) {
        return specialDataMapper.getSpecialData(specialZIp);
    }

    @Override
    public List<Map<String, Object>> getTaskNumByspecialZIp(String specialAIp, String specialZIp, Integer id, User user) {
        //去重，只用z端都匹配上取z端
        List<Map<String, Object>> list = new LinkedList<>();
        if (org.apache.commons.lang3.StringUtils.isBlank(specialZIp)) {
            specialZIp = "";
        }

        List<Integer> orgIds = Lists.newLinkedList();
        SpecialData specialData = specialDataMapper.selectByPrimaryKey(id);
        if (Objects.nonNull(specialData)) {
            if (specialData.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(specialData.getOrgId(), user);
            }
        }
        List<Map<String, Object>> snmps = specialDataMapper.getByTaskNum(specialZIp, orgIds);
        for (Map<String, Object> m : snmps) {
            List<Map<String, Object>> list2 = new ArrayList<>();
            for (Map<String, Object> snmp : snmps) {
                if ((m.get("id").equals(snmp.get("id")))) {
                    list2.add(snmp);
                }
            }
            if (list2.size() == 1) {
                list.add(list2.get(0));
            } else {
                for (Map<String, Object> l : list2) {
                    if ("z".equals(l.get("loc")) && !list.contains(l)) {
                        list.add(l);
                    }
                }
            }
        }
        return list;
    }

    @Override
    public List<Map<String, Object>> getSnmpTaskNumByIp(String specialAIp, String specialZIp, String devAIp, String devZIp, Integer id, User user) {
        if (StringUtils.isEmpty(devAIp)) {
            devAIp = "-1";
        }
        if (StringUtils.isEmpty(devZIp)) {
            devZIp = "-1";
        }
        List<Integer> orgIds = Lists.newLinkedList();
        SpecialData specialData = specialDataMapper.selectByPrimaryKey(id);
        if (Objects.nonNull(specialData)) {
            if (specialData.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(specialData.getOrgId(), user);
            }
        }
        //去重，如果a端与z端都匹配上取z端
        List<Map<String, Object>> list = new LinkedList<>();
        Collection<Map<String, Object>> snmps = specialDataMapper.getSnmpTaskNumByIp(specialAIp, specialZIp, devAIp, devZIp, orgIds);
        if (!CollectionUtils.isEmpty(snmps)) {
            // 代码去个重,按照 ID 升序排列 ，取最新的一条数据
            Map<String, Map<String, Object>> dataMaps = Maps.newHashMap();
            for (Map<String, Object> snmp : snmps) {
                Object snmpTaskCode = snmp.get("snmpTaskCode");
                if (Objects.nonNull(snmpTaskCode) && org.apache.commons.lang3.StringUtils.isNotBlank(snmpTaskCode.toString())) {
                    dataMaps.put(snmpTaskCode.toString(), snmp);
                }
            }
            snmps = dataMaps.values();
        }

        for (Map<String, Object> m : snmps) {
            List<Map<String, Object>> list2 = new ArrayList<>();
            for (Map<String, Object> snmp : snmps) {
                if ((m.get("id").equals(snmp.get("id")))) {
                    list2.add(snmp);
                }
            }
            if (list2.size() == 1) {
                list.add(list2.get(0));
            } else {
                for (Map<String, Object> l : list2) {
                    if ("z".equals(l.get("loc")) && !list.contains(l)) {
                        list.add(l);
                    }
                }
            }
        }
        return list;
    }

    @Override
    public List<SpecialData> getBySpecialNum(String specialNum) {
        List<SpecialData> specialDataList = specialDataMapper.getBySpecialNum(specialNum);
        if (!CollectionUtils.isEmpty(specialDataList)) {
            // 转换属性
            specialDataList.forEach(SpecialData::copyAttribute);
            return specialDataList;
        }
        return Collections.EMPTY_LIST;

    }

    @Override
    public List<SpecialData> getByReserveSpecialNum(String reserveSpecialNum) {
        List<SpecialData> specialDataList = specialDataMapper.getByReserveSpecialNum(reserveSpecialNum);
        if (!CollectionUtils.isEmpty(specialDataList)) {
            // 转换属性
            specialDataList.forEach(SpecialData::copyAttribute);
            return specialDataList;
        }
        return Collections.EMPTY_LIST;

    }

    @Override
    public void updateAllBySnmpCode(User user, List<String> codes) {
        List<SpecialData> list = new ArrayList<>();
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            list = specialDataMapper.selectAllBySnmpCode(null, null, codes);
            specialDataMapper.updateAllBySnmpCode(null, null, codes);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                list = specialDataMapper.selectAllBySnmpCode(user.getOrg().getChildrenIds(), null, codes);
                specialDataMapper.updateAllBySnmpCode(user.getOrg().getChildrenIds(), null, codes);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                list = specialDataMapper.selectAllBySnmpCode(user.getOrg().getChildrenIds(), null, codes);
                specialDataMapper.updateAllBySnmpCode(user.getOrg().getChildrenIds(), null, codes);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                list = specialDataMapper.selectAllBySnmpCode(null, user.getId(), codes);
                specialDataMapper.updateAllBySnmpCode(null, user.getId(), codes);
            }
        }
        //如果也绑定了拨测，应该将biz_link_id设置为该拨测的link_id
        if (!CollectionUtils.isEmpty(list)) {
            for (SpecialData specialData : list) {
                if (specialData.getDialConfigId() != null) {
                    SysDialConfig sysDialConfig = specialDataMapper.getDialConfigById(specialData.getDialConfigId());
                    if (sysDialConfig != null) {
                        Integer state = 0;
                        Integer startState = sysDialConfig.getStartState();
                        //SpecialData: 0:未关联，1：已启用，2：已暂停，3：删除中
                        if (startState == FIGURE_1) {
                            state = 1;
                        } else if (startState == FIGURE_0) {
                            state = 2;
                        }
                        specialDataMapper.updateBizLinkIdBySpecialId(specialData.getId(), sysDialConfig.getSysLinkId(), state);
                    } else {
                        specialDataMapper.updateDialConfigBySpecialId(specialData.getId());
                    }
                } else {
                    specialDataMapper.updateDialConfigBySpecialId(specialData.getId());
                }
            }
        }
    }

    @Override
    public List<SpecialData> verify(SpecialDataQuery specialDataQuery) {
        List<SpecialData> specialDataList = specialDataMapper.verify(specialDataQuery);
        if (!CollectionUtils.isEmpty(specialDataList)) {
            // 转换属性
            specialDataList.forEach(SpecialData::copyAttribute);
            return specialDataList;
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    public List<SpecialData> getAllList(User user, SpecialDataQuery specialDataQuery) {

        if (specialDataQuery != null) {
            if (!CollectionUtils.isEmpty(specialDataQuery.getGroupIds())) {
                List<Integer> specialIds = specialDataMapper.selectSpecialIdByGroupIds(specialDataQuery.getGroupIds());
                if (CollectionUtils.isEmpty(specialIds)) {
                    specialDataQuery.setSpecialIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
                } else {
                    specialDataQuery.setSpecialIds(specialIds);
                }
            }
        } else {
            specialDataQuery = new SpecialDataQuery();
        }

        specialDataQuery.setFieldName(getOrderFieldName(specialDataQuery));
        specialDataQuery.setOrderBy(getOrderByAscOrDesc(specialDataQuery.getOrderBy()));


        List<SpecialData> list = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            list = specialDataMapper.getAllList(null, null, specialDataQuery);
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                list = specialDataMapper.getAllList(user.getOrg().getChildrenIds(), null, specialDataQuery);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                list = specialDataMapper.getAllList(user.getOrg().getChildrenIds(), null, specialDataQuery);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                list = specialDataMapper.getAllList(null, user.getId(), specialDataQuery);
            }
        }

        List<SpecialTaskGroupPo> groupList = new ArrayList<>();
        if (specialDataQuery != null) {
            groupList = specialDataMapper.selectGroupAll();
            if (CollectionUtils.isEmpty(groupList)) {
                groupList = new ArrayList<>();
            }
        }

        for (SpecialData specialData : list) {
            specialData.copyAttribute();

            List<SpecialTaskGroupPo> groupInfosMap = groupList.stream().filter(it -> it.getTaskId().equals(specialData.getId())).collect(Collectors.toList());
            if (!CollectionUtils.isEmpty(groupInfosMap)) {
                List<Integer> groupIds = groupInfosMap.stream().map(m -> m.getGroupId()).collect(Collectors.toList());
                String groupName = groupInfosMap.stream().map(m -> m.getGroupName()).collect(Collectors.joining(","));
                specialData.setGroupIds(groupIds);
                specialData.setGroupNames(groupName);
            }
        }
        return list;
    }


    @Override
    public String getTemplatePath() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        boolean shieldAreas = internationalizationControlService.isShieldAreas();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            if (shieldAreas) {
                return "fileTemplate/specialData_en.xlsx";
            }
            return "fileTemplate/specialData_city_en.xlsx";
        }
        if (shieldAreas) {
            return "fileTemplate/specialData.xlsx";
        }
        return "fileTemplate/specialData_city.xlsx";

    }

    @Override
    public List<String> getCreateTitleList() {
        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("analysis.PrivateLineName"));
        title.add(localeMessage.getMessage("analysis.AII"));
        title.add(localeMessage.getMessage("specialdata.ZsideInternet"));
        title.add(localeMessage.getMessage("specialdata.Affiliation"));
        title.add(localeMessage.getMessage("specialdata.Operator"));
//        title.add(localeMessage.getMessage("specialdata.AsideDevice"));
        title.add(localeMessage.getMessage("specialdata.AsideDeviceIp"));
        title.add(localeMessage.getMessage("specialdata.ZendDeviceIp"));
        title.add(localeMessage.getMessage("specialdata.AsideDevice"));
        title.add(localeMessage.getMessage("specialdata.ZendDeviceName"));
        title.add(localeMessage.getMessage("specialdata.AEM"));
        title.add(localeMessage.getMessage("specialdata.ZEM"));
        title.add(localeMessage.getMessage("specialdata.AsidePortNumber"));
        title.add(localeMessage.getMessage("specialdata.ZsidePortNumber"));
        title.add(localeMessage.getMessage("specialdata.UpstreamBandwidth"));
        title.add(localeMessage.getMessage("specialdata.DownstreamBandwidth"));
        title.add("Qos");
        title.add(localeMessage.getMessage("specialdata.CircuitType"));
        title.add(localeMessage.getMessage("specialdata.PASR"));
        title.add(localeMessage.getMessage("specialdata.IdentifyTasks"));
        title.add(localeMessage.getMessage("alarm.group"));
        title.add(localeMessage.getMessage("specialdata.Note"));
        title.add(localeMessage.getMessage("probeTask.monitoringStatus")); // 检测状态
        return title;
    }


    @Override
    public List<String> getCreateTitleListTemp(Boolean shieldAreas) {
        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("SysDialConfigExportExcelEnum.No"));//序号-新增
        title.add(localeMessage.getMessage("specialdata.specialLineNum"));//专线编号-新增
        title.add(localeMessage.getMessage("analysis.PrivateLineName"));//专线名称
        title.add(localeMessage.getMessage("specialdata.Affiliation"));//机构
        title.add(localeMessage.getMessage("specialdata.Operator"));//运营商
        title.add(localeMessage.getMessage("specialdata.AsideDeviceIp"));//A端设备IP
        title.add(localeMessage.getMessage("analysis.AII"));//A端互联IP
        title.add(localeMessage.getMessage("specialdata.ZendDeviceIp"));//Z端设备IP
        title.add(localeMessage.getMessage("specialdata.ZsideInternet"));//Z端互联IP
        title.add(localeMessage.getMessage("specialdata.UpstreamBandwidth") + "(bps)");//上行带宽
        title.add(localeMessage.getMessage("specialdata.DownstreamBandwidth") + "(bps)");//下行带宽
        title.add(localeMessage.getMessage("specialdata.PASR"));//主备关系
        title.add(localeMessage.getMessage("specialdata.assPrimaryAndBackupNum"));//关联专线编号-新增
        title.add(localeMessage.getMessage("alarm.group"));//分组
        title.add("Qos");
        title.add(localeMessage.getMessage("specialdata.CircuitType"));//电路类型
        title.add(localeMessage.getMessage("specialdata.Note"));//备注
        //是否屏蔽地区-新增字段
        if (!shieldAreas) {
            title.add(localeMessage.getMessage("specialdata.aTerminalProvince")); // A端省份
            title.add(localeMessage.getMessage("specialdata.aTerminalCity")); // A端地市
            title.add(localeMessage.getMessage("specialdata.aTerminalDistrictCounty")); // A端区县
            title.add(localeMessage.getMessage("specialdata.zTerminalProvince")); // Z端省份
            title.add(localeMessage.getMessage("specialdata.zTerminalCity")); // Z端地市
            title.add(localeMessage.getMessage("specialdata.zEndDistrictCounty")); // Z端区县
        }
        //以下是导出多余的字段
        title.add(localeMessage.getMessage("specialdata.AsideDevice"));//A端设备名
        title.add(localeMessage.getMessage("specialdata.ZendDeviceName"));//Z端设备名
        title.add(localeMessage.getMessage("specialdata.AEM"));//A端设备厂商
        title.add(localeMessage.getMessage("specialdata.ZEM"));//Z端设备厂商
        title.add(localeMessage.getMessage("specialdata.AsidePortNumber"));//A端端口号
        title.add(localeMessage.getMessage("specialdata.ZsidePortNumber"));//Z端端口号
        title.add(localeMessage.getMessage("specialdata.IdentifyTasks"));//标识任务
        title.add(localeMessage.getMessage("probeTask.monitoringStatus"));//检测状态
        return title;
    }

    @Override
    public List<List<Object>> getExcleList(MultipartFile file) {
        try {
            InputStream inputStream = file.getInputStream();
            return ExcelUtils.readXlsxFirstSheet(inputStream);
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    @Override
    public List<List<Object>> assembleExcleList(String indexs, List<List<Object>> excleList) throws IOException {
        String[] titleList = indexs.split(",");
        List<List<Object>> templateList = this.getTemplateList();
        excleList = this.makeUp(excleList.get(0), excleList);
        for (int i = 1; i < excleList.size(); i++) {
            List<Object> template = new ArrayList<>();
            template.add(i);
            for (int j = 1; j < titleList.length; j++) {
                if ("".equals(titleList[j])) {
                    template.add(null);
                } else {
                    int index = Integer.parseInt(titleList[j]);
                    template.add(excleList.get(i).get(index));
                }
            }
            templateList.add(template);
        }

        return templateList;
    }

    @Override
    public List<String> getTitleList() throws IOException {
        List<List<Object>> excelTemplate = this.getTemplateList();
        //获取表头
        Set<String> titleIndicators = new HashSet<>(Arrays.asList("序号", "* 序号", "* No.", "No", "No."));
        String firstCell = excelTemplate.get(0).get(0).toString();
        Integer titleIndex = titleIndicators.contains(firstCell) ? 0 : 1;
        List<String> title = new ArrayList<>(excelTemplate.size());
        for (Object obj : excelTemplate.get(titleIndex)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }

    private List<List<Object>> getTemplateList() throws IOException {
        String fileName = getTemplatePath();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + fileName;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        return ExcelUtils.readXlsxFirstSheet(is);
    }

    @SuppressWarnings("static-access")
    @Override
    public List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0, size = excelList.size(); i < size; i++) {
            List<Object> list = excelList.get(i);
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < title.size()) {
                list.add("");
            }
            //设置为null数据
            for (int j = 0; j < list.size(); j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    list.set(j, "");
                } else {
                    list.set(j, replaceBlank(String.valueOf(obj)));
                }
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {  //清空空数据
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    @Override
    public boolean checkTitleList(List<Object> titleList) throws Exception {
        if (CollectionUtils.isEmpty(titleList)) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        List<String> titleTemplateList = getTitleList();
        if (CollectionUtils.isEmpty(titleTemplateList)) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        for (int i = 0, size = titleTemplateList.size(); i < size; i++) {
            Object title = titleList.get(i);
            String titleChinese = null != title ? title.toString().replace("* ", "") : "";
            String titleTemplate = StringUtils.isNotBlank(titleTemplateList.get(i)) ? titleTemplateList.get(i).replace("* ", "") : "";
            /*if (title == null || !titleTemplateList.get(i).equals(title.toString())) {
                return false;
            }*/
            if (StringUtils.isBlank(titleChinese) || !titleTemplate.equals(titleChinese)) {
                return false;
            }
        }

        return true;
    }

    @Override
    public VExcel checkdataList(List<Object> title, List<List<Object>> excleList, Map<String, Integer> orgIdMap, Map<Integer, List<Group>> orgGroupMap) {
        title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new ArrayList<>(excleList.size());
        List<List<Object>> completeList = new ArrayList<>(excleList.size());

        List<SpecialData> reserveSpecialList = getBySpecialNum(null);
        if (CollectionUtils.isEmpty(reserveSpecialList)) {
            reserveSpecialList = new ArrayList<>();
        }
        Map<String, Integer> operatorCodeMap = getOperator2CodeMap();
        if (CollectionUtils.isEmpty(operatorCodeMap)) {
            operatorCodeMap = new HashMap<String, Integer>();
        }
        Map<String, List<String>> keyAndSpecialNumMap = new HashMap<>();
        Map<String, SpecialData> specialNumMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(reserveSpecialList)) {
            for (SpecialData sd : reserveSpecialList) {
                String dbDevAIp = StringUtils.isNotBlank(sd.getDevAIp()) ? sd.getDevAIp() : "";
                String dbSpecialAIp = StringUtils.isNotBlank(sd.getSpecialAIp()) ? sd.getSpecialAIp() : "";
                String dbDevZIp = StringUtils.isNotBlank(sd.getDevZIp()) ? sd.getDevZIp() : "";
                String dbSpecialZIp = StringUtils.isNotBlank(sd.getSpecialZIp()) ? sd.getSpecialZIp() : "";
                String dbOrgIdAZIpAndIdKey = sd.getOrgId() + "_" + dbDevAIp + "_" + dbSpecialAIp + "_" + dbDevZIp + "_" + dbSpecialZIp;
                // 使用computeIfAbsent确保List存在
                keyAndSpecialNumMap.computeIfAbsent(dbOrgIdAZIpAndIdKey, k -> new ArrayList<>()).add(sd.getSpecialNum());
                specialNumMap.put(sd.getSpecialNum(), sd);
            }
        }
        for (List<Object> list : excleList) {
            if (list.size() > 23) {
                for (int i = 30; 23 <= i; i--) {
                    if (null != list.get(i)) {
                        list.remove(i);
                    }
                }
            }
            List<Object> checkData = checkData(title, list, reserveSpecialList, operatorCodeMap, orgIdMap, orgGroupMap, keyAndSpecialNumMap, specialNumMap);
            if (checkData == null) {
                repeatVoList.add(list);
            } else {
                completeList.add(checkData);
            }
        }
        excelPojo.setExcleList(completeList);
        excelPojo.setRepeatVoList(repeatVoList);
        return excelPojo;
    }


    @Override
    public Map<String, Integer> getOrgIdMap(User user) {
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        Map<String, Integer> orgIdMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(orgIds)) {
            List<Map<String, Object>> orgList = specialDataService.getAllOrg();
            /*List<Group> groupList = this.queryAllGroup(orgIds);*/
            if (!CollectionUtils.isEmpty(orgList)) {
                for (Map<String, Object> orgData : orgList) {
                    if (null != orgData.get("org_name") && null != orgData.get("id")) {
                        Integer orgId = Integer.parseInt(orgData.get("id").toString());
                        if (orgIds.contains(orgId)) {
                            orgIdMap.put(orgData.get("org_name").toString(), orgId);
                        }
                    }
                }
            }
        }
        return orgIdMap;
    }

    @Override
    public Map<Integer, List<Group>> getOrgGroupMap(Map<String, Integer> orgIdMap, User user) {
        Map<Integer, List<Group>> orgGroupMap = new HashMap<>();
        if (CollectionUtils.isEmpty(orgIdMap)) {
            return orgGroupMap;
        }
        List<Integer> orgIds = new LinkedList<>();
        orgIdMap.forEach((key, value) -> {
            orgIds.add(value);
        });
        for (Integer orgId : orgIds) {
            List<Integer> orgIdAllTemp = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            if (!CollectionUtils.isEmpty(orgIdAllTemp)) {
                List<Group> groupList = this.queryAllGroup(orgIdAllTemp);
                if (!CollectionUtils.isEmpty(groupList)) {
                    orgGroupMap.put(orgId, groupList);
                }
            }
        }
        return orgGroupMap;
    }

    public List<Object> checkData(List<Object> title, List<Object> data, List<SpecialData> specialList, Map<String, Integer> operatorCodeMap, Map<String, Integer> orgIdMap, Map<Integer, List<Group>> orgGroupMap, Map<String, List<String>> keyAndSpecialNumMap, Map<String, SpecialData> specialNumMap) {
        Object obj = data.get(0);
        if (obj == null || "".equals(obj.toString())) {
            data.add("[" + title.get(0) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else {
            if (!isNumeric(obj.toString())) {
                data.add("[" + title.get(0) + "]" + localeMessage.getMessage("specialdata.pleaseFillCorrectlyNo"));
                return null;
            }
        }
        // 专线编号
        obj = data.get(1);
        if (Objects.nonNull(obj) && org.apache.commons.lang3.StringUtils.isNotBlank(obj.toString())) {
            String specialNum = obj.toString();
            if (specialNum.length() > FIGURE_30) {
                data.add("[" + title.get(1) + localeMessage.getMessage("specialdata.3CA"));
                return null;
            }
        }
        //专线名称
        obj = data.get(2);
        if (obj != null) {
            if (obj.toString().length() > FIGURE_50) {
                data.add("[" + title.get(2) + localeMessage.getMessage("specialdata.ETLIIRTBLT2C"));
                return null;
            }
        }
        // 组织机构
        obj = data.get(3);
        if (obj != null && !"".equals(obj)) {
            if (obj.toString().length() > FIGURE_50) {
                data.add("[" + title.get(3) + localeMessage.getMessage("specialdata.ETLIIRTBLT2C"));
                return null;
            }
            if (null == orgIdMap.get(obj.toString())) {
                data.add("[" + title.get(3) + "]" + localeMessage.getMessage("specialdata.specialOrgNameNotExist"));
                return null;
            }
        } else {
            data.add("[" + title.get(3) + "]" + localeMessage.getMessage("specialdata.specialOrgNameNotExist"));
            return null;
        }
        Integer orgId = orgIdMap.get(obj.toString());

        obj = data.get(4);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(4) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (operatorCodeMap.get(String.valueOf(obj)) == null) {
            data.add("[" + title.get(4) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        }

        obj = data.get(5);
        if (obj != null && org.apache.commons.lang3.StringUtils.isNotBlank(obj.toString())) {
            // 防止 nat IP 地址
            if (!IPPoolUtil.isIp(obj.toString())) {
                data.add("[" + title.get(5) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
        }
        obj = data.get(6);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(6) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (!IPPoolUtil.isIp(String.valueOf(obj))) {
            data.add("[" + title.get(6) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        }
        obj = data.get(7);
        if (obj != null && org.apache.commons.lang3.StringUtils.isNotBlank(obj.toString())) {
            if (!IPPoolUtil.isIp(obj.toString())) {
                data.add("[" + title.get(7) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
        }
        obj = data.get(8);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(8) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (!IPPoolUtil.isIp(String.valueOf(obj))) {
            data.add("[" + title.get(8) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        }
        if (data.get(FIGURE_6) == null || "".equals(String.valueOf(data.get(FIGURE_6)))) {
            String str = String.valueOf(obj);
            //TODO IPV4 才会有的逻辑
            if (IpVerify.verifyIPv4(str)) {
                String[] arr = str.split("\\.");
                Integer end = Integer.valueOf(arr[3]);
                Integer index = end == 255 ? 2 : end % 2 == 0 ? -1 : 1;
                long ip2int = IPPoolUtil.ip2int(str);
                String int2ip = IPPoolUtil.int2ip(ip2int + index);
                data.set(5, int2ip);
            }
        }


        obj = data.get(9);
        if (obj != null && org.apache.commons.lang3.StringUtils.isNotBlank(obj.toString())) {
            if (!CheckUtil.isValidBandwidth(obj.toString())) {
                data.add("[" + title.get(9) + "]" + localeMessage.getMessage("phytopo.dataIllegal"));
                return null;
            }
        }

        obj = data.get(10);
        if (obj != null && org.apache.commons.lang3.StringUtils.isNotBlank(obj.toString())) {
            if (!CheckUtil.isValidBandwidth(obj.toString())) {
                data.add("[" + title.get(10) + "]" + localeMessage.getMessage("phytopo.dataIllegal"));
                return null;
            }
        }

        /*if (!(data.get(FIGURE_9) == null || "".equals(String.valueOf(data.get(FIGURE_9))))
                && (data.get(10) == null || "".equals(String.valueOf(data.get(10))))) {
            data.set(10, data.get(9));
        } else if ((data.get(FIGURE_9) == null || "".equals(String.valueOf(data.get(FIGURE_9))))
                && !(data.get(10) == null || "".equals(String.valueOf(data.get(10))))) {
            data.set(9, data.get(10));
        }*/
        //主备关系
        obj = data.get(11);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(11) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (EquipmentRelatEnum.code(obj.toString()) == null) {
            data.add("[" + title.get(11) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        } else if (EquipmentRelatEnum.code(obj.toString()) != EquipmentRelatEnum.RELAT_NO.code()) {
            obj = data.get(12);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(12) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            }
            if (String.valueOf(obj).equals(data.get(1))) {
                data.add("[" + title.get(12) + localeMessage.getMessage("specialdata.cannotBeUsed") + "[" + title.get(1) + localeMessage.getMessage("specialdata.Unanimous"));
                return null;
            }
            final String text = obj.toString();
            /*SpecialData reserveSpecial = specialList.stream().filter(specialData -> {
                return Objects.equals(specialData.getSpecialNum(), text);
            }).findFirst().orElse(null);*/
            SpecialData reserveSpecial = specialNumMap.getOrDefault(text, null);
            if (reserveSpecial == null) {
                data.add("[" + title.get(12) + localeMessage.getMessage("specialdata.ADLNDNEPRI"));
                return null;
            }
            //根据“机构+A端设备IP+A端互联IP+Z端设备IP+Z端互联IP”作为唯一标识作为key,如果存在则修改，不存在则新增
            String devAIp = null != data.get(5) ? data.get(5).toString() : "";
            String specialAIp = null != data.get(6) ? data.get(6).toString() : "";
            String devZIp = null != data.get(7) ? data.get(7).toString() : "";
            String specialZIp = null != data.get(8) ? data.get(8).toString() : "";
            //对比导入key值和数据库中的key数据存在
            String orgIdAZIpAndIdKey = orgId + "_" + devAIp + "_" + specialAIp + "_" + devZIp + "_" + specialZIp;
            List<String> dbSpecialNums = keyAndSpecialNumMap.getOrDefault(orgIdAZIpAndIdKey, null);
            if (Objects.nonNull(reserveSpecial.getEquipmentRelat()) &&
                    reserveSpecial.getEquipmentRelat() != FIGURE_4) {
                if (!CollectionUtils.isEmpty(dbSpecialNums)) {
                    if (!dbSpecialNums.contains(reserveSpecial.getReserveSpecialNum())) {
                        data.add("[" + title.get(12) + localeMessage.getMessage("specialdata.MROTDLAWTDLNMBNTBA"));
                        return null;
                    }
                } else {
                    data.add("[" + title.get(12) + localeMessage.getMessage("specialdata.MROTDLAWTDLNMBNTBA"));
                    return null;
                }
            }

        } else if (EquipmentRelatEnum.code(obj.toString()) == EquipmentRelatEnum.RELAT_NO.code()) {
            obj = data.get(12);
            if (null != obj && StringUtils.isNotBlank(obj.toString())) {
                data.add("[" + title.get(12) + localeMessage.getMessage("specialdata.equipmentRelatEnumNo"));
                return null;
            }
        }
        // 验证分组信息
        obj = data.get(13);
        if (obj != null && StringUtils.isNotEmpty(obj.toString())) {
            /*List<Group> groups = orgGroupMap.get(orgId);*/
            /*if(CollectionUtils.isEmpty(groups)){
                data.add("["+localeMessage.getMessage("specialdata.GROUP.ERROR")+"]");
                return null;
            }*/
            /*List<String> dbOrgGroupNames = groups.stream().filter(group->StringUtils.isNotBlank(group.getName())).map(group->group.getName()).collect(Collectors.toList());*/
            List<String> groupNames = ListUtils.StringToListStr(obj.toString());
            for (String name : groupNames) {
                // 目前只判断长度限制
                if (name.length() > BaseConstant.FIGURE_50) {
                    data.add("[" + title.get(13) + "]" + String.format(MessageEnum.COMMON_PROMPT_PLACEHOLDER_LENGTH.lable(), name, 1, 50));
                    return null;
                }
                /*if(!dbOrgGroupNames.contains(name)){
                    data.add("['" +name+"'"+ localeMessage.getMessage("specialdata.GROUP.ERROR")+"]");
                    return null;
                }*/
            }
        }
        // Qos
        obj = data.get(14);
        if (obj != null) {
            if (obj.toString().length() > FIGURE_50) {
                data.add("[" + title.get(14) + localeMessage.getMessage("specialdata.ETLIIRTBLT2C"));
                return null;
            }
        }
        // 电路类型
        obj = data.get(15);
        if (obj != null) {
            if (obj.toString().length() > FIGURE_50) {
                data.add("[" + title.get(15) + localeMessage.getMessage("specialdata.ETLIIRTBLT2C"));
                return null;
            }
        }
        // 备注
        obj = data.get(16);
        if (obj != null) {
            if (obj.toString().length() > 200) {
                data.add("[" + title.get(16) + localeMessage.getMessage("specialdata.remarkLengthLimit"));
                return null;
            }
        }
        return data;
    }

    //验证数字
    public static boolean isNumeric(String str) {
        if (str == null || str.trim().isEmpty()) {
            return false;
        }
        return str.matches("-?\\d+(\\.\\d+)?");
    }


    @Override
    public VExcel checkArea(VExcel excelPojo) {
        List<List<Object>> addList = new ArrayList<>();
        //16         17   18      19         20   21
        //A端省份	A端地市	A端区县	Z端省份	Z端地市	Z端区县


        Map<Integer, String> areaDataMap = new HashMap<>(8);
        for (List<Object> objects : excelPojo.getExcleList()) {
            /*String provinceAname = String.valueOf(objects.get(16));//A端省份
            String cityAname = String.valueOf(objects.get(17));//A端地市
            String areaAname = String.valueOf(objects.get(18));//A端区县
            String provinceZname = String.valueOf(objects.get(19));//Z端省份
            String cityZname = String.valueOf(objects.get(20));//Z端地市
            String areaZname = String.valueOf(objects.get(21));//Z端区县*/
            String provinceAname = String.valueOf(objects.get(17));//A端省份
            String cityAname = String.valueOf(objects.get(18));//A端地市
            String areaAname = String.valueOf(objects.get(19));//A端区县
            String provinceZname = String.valueOf(objects.get(20));//Z端省份
            String cityZname = String.valueOf(objects.get(21));//Z端地市
            String areaZname = String.valueOf(objects.get(22));//Z端区县

            areaDataMap.clear();
            Set<String> errorMsg = new HashSet<>();
            //A端判断
            if (
                    StringUtils.isNotBlank(provinceAname) ||
                            StringUtils.isNotBlank(cityAname) ||
                            StringUtils.isNotBlank(areaAname)) {

                if (StringUtils.isNotBlank(areaAname)) {

                    if (StringUtils.isBlank(cityAname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.AEndCityDoesEmpty"));
                    }
                    if (StringUtils.isBlank(provinceAname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.PADNE_EMPTY"));
                    }
                }

                if (StringUtils.isNotBlank(cityAname)) {
                    if (StringUtils.isBlank(provinceAname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.PADNE_EMPTY"));
                    }
                }
            }

            //Z端判断
            if (
                    StringUtils.isNotBlank(provinceZname) ||
                            StringUtils.isNotBlank(cityZname) ||
                            StringUtils.isNotBlank(areaZname)) {

                if (StringUtils.isNotBlank(areaZname)) {

                    if (StringUtils.isBlank(cityZname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.ZTCDNE_EMPTY"));
                    }
                    if (StringUtils.isBlank(provinceZname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.ZEPDNE_EMPTY"));
                    }
                }

                if (StringUtils.isNotBlank(cityZname)) {
                    if (StringUtils.isBlank(provinceZname)) {
                        errorMsg.add(localeMessage.getMessage("specialdata.ZEPDNE_EMPTY"));
                    }
                }
            }

            ProvincePo provincePoA = null;
            if (StringUtils.isNotEmpty(provinceAname)) {
                provincePoA = getProvinceByName(provinceAname);
                if (provincePoA == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.PADNE"));
                } else {
                    /*areaDataMap.put(16,provincePoA.getProvinceid());*/
                    areaDataMap.put(17, provincePoA.getProvince());
                }
            }
            CityPo cityPoA = null;
            if (StringUtils.isNotEmpty(cityAname) && Objects.nonNull(provincePoA)) {
                cityPoA = getCityByName(cityAname, provincePoA.getProvinceid());
                if (cityPoA == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.AEndCityDoes"));
                } else {
                    /*areaDataMap.put(17,cityPoA.getCityid());*/
                    areaDataMap.put(18, cityPoA.getCity());
                }
            }
            if (StringUtils.isNotEmpty(areaAname) && Objects.nonNull(cityPoA)) {
                AreaPo areaPoA = getAreaByName(areaAname, cityPoA.getCityid());
                if (areaPoA == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.DADNE"));
                } else {
                    /*areaDataMap.put(18,areaPoA.getAreaid());*/
                    areaDataMap.put(19, areaPoA.getArea());
                }
            }

            ProvincePo provincePoZ = null;
            if (StringUtils.isNotEmpty(provinceZname)) {
                provincePoZ = getProvinceByName(provinceZname);
                if (provincePoZ == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.ZEPDNE"));
                } else {
                    /*areaDataMap.put(19,provincePoZ.getProvinceid());*/
                    areaDataMap.put(20, provincePoZ.getProvince());
                }
            }
            CityPo cityPoZ = null;
            if (StringUtils.isNotEmpty(cityZname) && Objects.nonNull(provincePoZ)) {
                cityPoZ = getCityByName(cityZname, provincePoZ.getProvinceid());
                if (cityPoZ == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.ZTCDNE"));
                } else {
                    /*areaDataMap.put(20,cityPoZ.getCityid());*/
                    areaDataMap.put(21, cityPoZ.getCity());
                }
            }
            if (StringUtils.isNotEmpty(areaZname) && Objects.nonNull(cityPoZ)) {
                AreaPo areaPoZ = getAreaByName(areaZname, cityPoZ.getCityid());
                if (areaPoZ == null) {
                    errorMsg.add(localeMessage.getMessage("specialdata.ZEDACDNE"));
                } else {
                    /*areaDataMap.put(21,areaPoZ.getAreaid());*/
                    areaDataMap.put(22, areaPoZ.getArea());
                }
            }

            if (!CollectionUtils.isEmpty(errorMsg)) {
                objects.add(StringUtils.join(errorMsg, ","));
                excelPojo.getRepeatVoList().add(objects);
                continue;
            }
            if (!CollectionUtils.isEmpty(areaDataMap)) {
                for (Map.Entry<Integer, String> entry : areaDataMap.entrySet()) {
                    objects.set(entry.getKey(), entry.getValue());
                }
            }


            addList.add(objects);
        }
        excelPojo.setExcleList(addList);
        return excelPojo;
    }

    public ProvincePo getProvinceByName(String name) {
        return specialDataMapper.getProvinceByName(name);
    }

    public CityPo getCityByName(String cityName, String provinceid) {
        return specialDataMapper.getCityByName(cityName, provinceid);
    }

    public AreaPo getAreaByName(String areaName, String cityid) {
        return specialDataMapper.getAreaByName(areaName, cityid);
    }

    @Override
    public Map<String, List<Object>> getExcelMap(VExcel excelPojo, Map<String, Integer> orgIdMap, Integer... arr) {
        List<List<Object>> lists = excelPojo.getExcleList();
        int size = lists.size();
        Map<String, List<Object>> map = new HashMap<>(size);
        List<List<Object>> excleList = new ArrayList<>(size);

        // 是否是专线号去重
        boolean specialNumDuplicate = arr.length == 1 && arr[0] == 1;
        Boolean associationNumIsempty = false;
        for (List<Object> list : lists) {
            List<String> keys = new ArrayList<>();
            for (Integer index : arr) {
                Object o = list.get(index);
                if (Objects.nonNull(o) && org.apache.commons.lang3.StringUtils.isNotBlank(o.toString())) {
                    keys.add(IpVerify.getShortIPv6(o.toString()));
                } else {
                    if (index == 12 || index == 1) {//当关联编号为空时不去重/专线编号为空不去重
                        excleList.add(list);
                        associationNumIsempty = true;
                        break;
                    }
                }
            }
            if (associationNumIsempty) {
                associationNumIsempty = false;
                continue;
            }
            /*if (orgId != null) {
                keys.add(String.valueOf(orgId));
            }*/
            String key = "";
            //专线编号判断是全系统的
            if (arr.length == 1 && (arr[0] == 1 || arr[0] == 12)) {
                key = StringUtils.join(keys, "");
            } else {
                if (null != orgIdMap.get(list.get(3).toString())) {
                    keys.add(String.valueOf(orgIdMap.get(list.get(3).toString())));
                }
                key = StringUtils.join(keys, SEPARATOR_1);
            }
            if (specialNumDuplicate && org.apache.commons.lang3.StringUtils.isBlank(key)) {
                map.putIfAbsent(key, Lists.newLinkedList());
                map.get(key).add(list);
                excleList.add(list);
            } else if ("".equals(key) || map.get(key) == null) {
                map.putIfAbsent(key, Lists.newLinkedList());
                map.get(key).add(list);
                excleList.add(list);
            }
        }

        excelPojo.setExcleList(excleList);
        return map;
    }

    private String getKey(Integer orgId, List<Object> list, Integer... arr) {
        StringBuffer buffer = new StringBuffer();
        for (Integer index : arr) {
            buffer.append(list.get(index).toString());
        }
        if (Objects.nonNull(orgId)) {
            buffer.append(orgId);
        }
        return buffer.toString();

    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updates(List<List<Object>> repeatVoList, Integer orgId, HttpServletRequest request) {
        for (List<Object> list : repeatVoList) {
            if (list.size() < 20) {
                continue;
            }

            SpecialData specialData = new SpecialData();
            String specialNum = String.valueOf(list.get(1));
            if (StringUtils.isEmpty(specialNum)) {
                specialNum = this.createSpecialNum();
                specialData.setSpecialNum(specialNum);
            } else {
                specialData.setSpecialNum(specialNum);
            }
            specialData.setName(String.valueOf(list.get(2)));
            specialData.setOperator(OperatorsEnum.code(String.valueOf(list.get(3))));
            if (specialData.getOperator() == null) {
                specialData.setOperator(6);
            }

//            String orgName = String.valueOf(list.get(4));
//            Org org = this.getOrg(orgName,orgId, request);
            specialData.setOrgId(orgId);

            specialData.setSpecialNum2(specialData.getSpecialNum());
            specialData.setDevAIp(String.valueOf(list.get(4)));
            specialData.setSpecialAIp(String.valueOf(list.get(5)));
            specialData.setDevZIp(String.valueOf(list.get(6)));
            specialData.setSpecialZIp(String.valueOf(list.get(7)));
            specialData.setUpstreamBandwidth(String.valueOf(list.get(8)));
            specialData.setDownstreamBandwidth(String.valueOf(list.get(9)));

            specialData.setEquipmentRelat(EquipmentRelatEnum.code(String.valueOf(list.get(10))));
            if (specialData.getEquipmentRelat() == EquipmentRelatEnum.RELAT_NO.code()) {
                specialData.setReserveSpecialNum(specialData.getSpecialNum());
            } else {
                specialData.setReserveSpecialNum(String.valueOf(list.get(11)));
            }
            specialData.setRemarks(String.valueOf(list.get(13)));

            specialData.setProvinceA(String.valueOf(list.get(14)));
            specialData.setCityA(String.valueOf(list.get(15)));
            specialData.setAreaA(String.valueOf(list.get(16)));
            specialData.setProvinceZ(String.valueOf(list.get(17)));
            specialData.setCityZ(String.valueOf(list.get(18)));
            specialData.setAreaZ(String.valueOf(list.get(19)));
            specialData.setId(Integer.valueOf(String.valueOf(list.get(21))));
            specialData.setUpdateTime(new Date());

            specialDataMapper.updateByPrimaryKeySelective(specialData);

        }
    }

    private Org queryOrg(String name) {
        List<Org> list = orgQueryService.queryOrgByName(name);
        if (list.size() > 0) {
            return list.get(0);
        }
        return null;
    }

    private Org getOrg(String name, Integer orgId, HttpServletRequest request) {
        Org org = this.queryOrg(name);
        if (org == null) {
            org = this.addOrg(name, orgId, request);
        }
        return org;
    }

    public Org addOrg(String name, Integer orgId, HttpServletRequest request) {

        String url = serviceUrl + "/org/add";
        HttpHeaders headers = new HttpHeaders();
        headers.add("tokenId", request.getHeader("tokenId"));
        headers.add("Cookie", request.getHeader("Cookie"));
        headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
        MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
        params.add("orgName", name);
        params.add("parentId", String.valueOf(orgId));
        params.add("orgCode", name);
        HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(params, headers);
        String str = restTemplate.postForObject(url, requestEntity, String.class);
        JSONObject resObj = JSONObject.parseObject(str);
        logger.info("add org result:" + resObj);
        if (resObj.getInteger(CODE) == MessageEnum.SUCCESS.code()) {
            return this.queryOrg(name);
        }
        return null;
    }

    @Override
    public void addData(List<List<Object>> excelList, User user, Integer orgId, HttpServletRequest request) {

        CompletableFuture<Map<String, String>> internationOperatorFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<String, String> operatorMap = queryInternationOperatorList();
            logger.info("数据库 queryInternationOperatorList 时间：{}", System.currentTimeMillis() - start);
            return operatorMap;
        });

        CompletableFuture<Boolean> areaFuture = CompletableFuture.supplyAsync(() -> {
            // 是否屏蔽地域
            long start = System.currentTimeMillis();
            boolean shieldAreas = internationalizationControlService.isShieldAreas();
            logger.info("数据库 isShieldAreas 时间：{}", System.currentTimeMillis() - start);
            return shieldAreas;
        });

        CompletableFuture<List<SpecialData>> specialNumFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<SpecialData> specialLists = queryBySpecialNumList(excelList);
            logger.info("数据库 queryBySpecialNumList 时间：{}", System.currentTimeMillis() - start);
            return specialLists;
        });

        CompletableFuture<List<Group>> groupFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Group> groupList = specialDataMapper.selectGroupByOrgId(orgId);
            logger.info("数据库 selectGroupByOrgId 时间：{}", System.currentTimeMillis() - start);
            if (CollectionUtils.isEmpty(groupList)) {
                groupList = new ArrayList<>();
            }
            return groupList;
        });

        List<SpecialData> specialLists;
        List<Group> groupList;
        Map<String, String> operatorMap;
        boolean shieldAreas;

        // 等待查询完成
        CompletableFuture.allOf(areaFuture, internationOperatorFuture, specialNumFuture, groupFuture).join();
        try {
            shieldAreas = areaFuture.get();
            operatorMap = internationOperatorFuture.get();
            specialLists = specialNumFuture.get();
            groupList = groupFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        List<SpecialDataSaveObject> saveData = new ArrayList<>(excelList.size());
        Set<String> addGroupName = new HashSet<>();

        long start = System.currentTimeMillis();
        // 处理数据
        excelList.stream().forEach(list -> {
            SpecialData specialData = new SpecialData();
            String special_num = String.valueOf(list.get(1));
            if (StringUtils.isEmpty(special_num)) {
                special_num = this.createSpecialNum();
            }
            specialData.setGroupNameAll(Lists.newArrayList());
            specialData.setCreatorId(user.getId());
            specialData.setSpecialNum(special_num);
            specialData.setName(String.valueOf(list.get(2)));
            String operatorStr = String.valueOf(list.get(3));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(operatorStr)) {
                specialData.setOperator(Integer.valueOf(operatorMap.getOrDefault(operatorStr, "6")));
            } else {
                specialData.setOperator(6);
            }
            specialData.setOrgId(orgId);
            specialData.setSpecialNum2(specialData.getSpecialNum());
            specialData.setDevAIp(String.valueOf(list.get(4)));
            specialData.setSpecialAIp(String.valueOf(list.get(5)));
            specialData.setDevZIp(String.valueOf(list.get(6)));
            specialData.setSpecialZIp(String.valueOf(list.get(7)));
            specialData.setUpstreamBandwidth(String.valueOf(list.get(8)));
            specialData.setDownstreamBandwidth(String.valueOf(list.get(9)));
            // 下面的代码，执行顺序不能改动
            specialData.copyAttributeToShow();

            // A端设备IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getDevAIp())) {
                specialData.setDevAIp(IpVerify.getShortIPv6(specialData.getDevAIp()));
            }
            // z端设备IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getDevZIp())) {
                specialData.setDevZIp(IpVerify.getShortIPv6(specialData.getDevZIp()));
            }
            // A端互联IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getSpecialAIp())) {
                specialData.setSpecialAIp(IpVerify.getShortIPv6(specialData.getSpecialAIp()));
            }
            // Z端互联IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getSpecialZIp())) {
                specialData.setSpecialZIp(IpVerify.getShortIPv6(specialData.getSpecialZIp()));
            }


            SpecialData reserveSpecial = null;
            specialData.setEquipmentRelat(EquipmentRelatEnum.code(String.valueOf(list.get(10))));
            if (Objects.nonNull(specialData.getEquipmentRelat()) &&
                    specialData.getEquipmentRelat() != EquipmentRelatEnum.RELAT_NO.code()) {
                String reserveSpecialNum = String.valueOf(list.get(11));
                reserveSpecial = specialLists.stream().filter(sd -> {
                    return Objects.equals(sd.getSpecialNum(), reserveSpecialNum);
                }).findFirst().orElse(null);

                reserveSpecial.setReserveSpecialNum(specialData.getSpecialNum());
                specialData.setReserveSpecialNum(reserveSpecialNum);
                if (specialData.getEquipmentRelat() == 1) {
                    reserveSpecial.setEquipmentRelat(2);//备用
                } else if (specialData.getEquipmentRelat() == 2) {
                    reserveSpecial.setEquipmentRelat(1);//主用
                } else if (specialData.getEquipmentRelat() == 3) {
                    reserveSpecial.setEquipmentRelat(3);//负载均衡
                }
            }
            // 添加分组
            String groupNames = String.valueOf(list.get(12));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(groupNames)) {
                List<String> groupNameStr = ListUtils.StringToListStr(groupNames);
                List<Integer> groupIds = specialData.getGroupIds();
                if (CollectionUtils.isEmpty(groupIds)) {
                    groupIds = Lists.newArrayList();
                }
                List<String> groupNameAll = specialData.getGroupNameAll();
                if (CollectionUtils.isEmpty(groupNameAll)) {
                    groupNameAll = Lists.newArrayList();
                }
                for (String groupName : groupNameStr) {
                    List<Group> groups = groupList.stream().filter(group ->
                            org.apache.commons.lang3.StringUtils.equals(groupName, group.getName())).collect(Collectors.toList());
                    if (CollectionUtils.isEmpty(groups)) {
                        groupNameAll.add(groupName);
                        addGroupName.add(groupName);
                    } else {
                        groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
                    }
                }
                specialData.setGroupIds(groupIds);
                specialData.setGroupNameAll(groupNameAll);

            }
            specialData.setQos(String.valueOf(list.get(13)));
            specialData.setCircuitType(String.valueOf(list.get(14)));
            // 15 备注
            specialData.setRemarks(String.valueOf(list.get(15)));
            if (!shieldAreas) {
                if (list.size() > 16) {
                    specialData.setAddAreasState(true);
                    specialData.setProvinceA(String.valueOf(list.get(16)));
                    specialData.setCityA(String.valueOf(list.get(17)));
                    specialData.setAreaA(String.valueOf(list.get(18)));
                    specialData.setProvinceZ(String.valueOf(list.get(19)));
                    specialData.setCityZ(String.valueOf(list.get(20)));
                    specialData.setAreaZ(String.valueOf(list.get(21)));
                }
            }
            specialData.setCreateTime(new Date());
            specialData.setUpdateTime(new Date());
            specialData.setDeleteFlag(0);
            specialData.setExcelExportState(true);

            saveData.add(new SpecialDataSaveObject(specialData, reserveSpecial));
        });

        logger.info("数据库 saveData.add 时间：{}", System.currentTimeMillis() - start);
        //插入数据库

        start = System.currentTimeMillis();
        specialDataService.addSave(addGroupName, saveData, user, orgId);

        logger.info("数据库 addSave 入库 时间：{}", System.currentTimeMillis() - start);
    }

    private Map<String, String> queryInternationOperatorList() {
        Map<String, String> operatorMap = new LinkedHashMap<>();
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getLable(), dataTable.getValue());
            }
        }
        return operatorMap;
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public void addSave(Set<String> addGroupName, Object data, User user, Integer orgId) {
        // 添加新的分组
        List<Group> groups = null;
        if (!CollectionUtils.isEmpty(addGroupName)) {
            groups = specialDataService.saveGroup(addGroupName, user.getId(), orgId);
        }
        List<SpecialDataSaveObject> saveData = (List<SpecialDataSaveObject>) data;
        for (SpecialDataSaveObject save : saveData) {
            SpecialData specialData = save.getSpecialData();
            List<String> groupNameAll = specialData.getGroupNameAll();
            if (!CollectionUtils.isEmpty(groupNameAll)) {
                List<Integer> groupIds = specialData.getGroupIds();
                if (CollectionUtils.isEmpty(groupIds)) {
                    groupIds = Lists.newArrayList();
                }
                for (String groupName : groupNameAll) {
                    List<Group> newGroups = groups.stream().filter(group ->
                            org.apache.commons.lang3.StringUtils.equals(groupName, group.getName())).collect(Collectors.toList());
                    if (!CollectionUtils.isEmpty(newGroups)) {
                        groupIds.addAll(Lists.newArrayList(newGroups.stream().map(Group::getId).collect(Collectors.toSet())));
                    }
                }
                specialData.setGroupNameAll(null);
                specialData.setGroupIds(groupIds);
            }
            specialDataService.save(save.getSpecialData(), save.getReserveSpecial());
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void adds(List<List<Object>> excelList, User user, HttpServletRequest request, Map<String, Integer> orgIdMap, Map<Integer, List<Group>> orgGroupMap) {

        Map<String, String> operatorMap = new HashMap<>(10);
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getLable(), dataTable.getValue());
            }
        }
        // 是否屏蔽地域
        boolean shieldAreas = internationalizationControlService.isShieldAreas();
        //“机构+A端设备IP+A端互联IP+Z端设备IP+Z端互联IP”作为唯一标识
        Map<String, SpecialData> orgIdAZIpAndIdMap = new HashMap<>();
        List<SpecialData> specialLists = specialDataMapper.getBySpecialNum(null);
        if (CollectionUtils.isEmpty(specialLists)) {
            specialLists = new ArrayList<>();
        } else {
            specialLists.forEach(item -> {
                String devAIp = StringUtils.isNotBlank(item.getDevAIp()) ? item.getDevAIp() : "";
                String specialAIp = StringUtils.isNotBlank(item.getSpecialAIp()) ? item.getSpecialAIp() : "";
                String devZIp = StringUtils.isNotBlank(item.getDevZIp()) ? item.getDevZIp() : "";
                String specialZIp = StringUtils.isNotBlank(item.getSpecialZIp()) ? item.getSpecialZIp() : "";
                String orgIdAZIpAndIdKey = item.getOrgId() + "_" + devAIp + "_" + specialAIp + "_" + devZIp + "_" + specialZIp;
                orgIdAZIpAndIdMap.put(orgIdAZIpAndIdKey, item);
            });
        }

        /*List<Group> groupList = specialDataMapper.selectGroupByOrgId(null);
        if (CollectionUtils.isEmpty(groupList)) {
            groupList = new ArrayList<>();
        }*/

        /*List<SpecialDataSaveObject> saveData = new ArrayList<>(excelList.size());*/
        List<SpecialDataSaveObject> saveData = new ArrayList<>();
        List<SpecialDataSaveObject> updateData = new ArrayList<>();
        Set<String> addGroupName = new HashSet<>();
        Map<Integer, Set<String>> addGroupNameMap = new HashMap<>();
        for (List<Object> list : excelList) {

            SpecialData specialData = new SpecialData();
            String special_num = String.valueOf(list.get(1));
            if (StringUtils.isEmpty(special_num)) {
                special_num = this.createSpecialNum();
            }
            specialData.setGroupNameAll(Lists.newArrayList());
            specialData.setCreatorId(user.getId());
            specialData.setSpecialNum(special_num);
            specialData.setName(String.valueOf(list.get(2)));
            String operatorStr = String.valueOf(list.get(4));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(operatorStr)) {
                specialData.setOperator(Integer.valueOf(operatorMap.getOrDefault(operatorStr, "6")));
            } else {
                specialData.setOperator(6);
            }
            if (null != list.get(3)) {
                Integer orgId = orgIdMap.get(list.get(3).toString());
                if (null != orgId) {
                    specialData.setOrgId(orgId);
                } else {
                    continue;
                }
            } else {
                continue;
            }
            /*specialData.setOrgId(orgId);*/
            specialData.setSpecialNum2(specialData.getSpecialNum());
            specialData.setDevAIp(String.valueOf(list.get(5)));
            specialData.setSpecialAIp(String.valueOf(list.get(6)));
            specialData.setDevZIp(String.valueOf(list.get(7)));
            specialData.setSpecialZIp(String.valueOf(list.get(8)));
            specialData.setUpstreamBandwidth(String.valueOf(list.get(9)));
            specialData.setDownstreamBandwidth(String.valueOf(list.get(10)));
            // 下面的代码，执行顺序不能改动
            specialData.copyAttributeToShow();

            // A端设备IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getDevAIp())) {
                specialData.setDevAIp(IpVerify.getShortIPv6(specialData.getDevAIp()));
            }
            // z端设备IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getDevZIp())) {
                specialData.setDevZIp(IpVerify.getShortIPv6(specialData.getDevZIp()));
            }
            // A端互联IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getSpecialAIp())) {
                specialData.setSpecialAIp(IpVerify.getShortIPv6(specialData.getSpecialAIp()));
            }
            // Z端互联IP缩写ipv6
            if (StringUtils.isNotEmpty(specialData.getSpecialZIp())) {
                specialData.setSpecialZIp(IpVerify.getShortIPv6(specialData.getSpecialZIp()));
            }


            SpecialData reserveSpecial = null;
            specialData.setEquipmentRelat(EquipmentRelatEnum.code(String.valueOf(list.get(11))));
            if (specialData.getEquipmentRelat() != EquipmentRelatEnum.RELAT_NO.code()) {
                String reserveSpecialNum = String.valueOf(list.get(12));
                reserveSpecial = specialLists.stream().filter(sd -> {
                    return Objects.equals(sd.getSpecialNum(), reserveSpecialNum);
                }).findFirst().orElse(null);

                reserveSpecial.setReserveSpecialNum(specialData.getSpecialNum());
                specialData.setReserveSpecialNum(reserveSpecialNum);
                if (specialData.getEquipmentRelat() == 1) {
                    reserveSpecial.setEquipmentRelat(2);//备用
                } else if (specialData.getEquipmentRelat() == 2) {
                    reserveSpecial.setEquipmentRelat(1);//主用
                } else if (specialData.getEquipmentRelat() == 3) {
                    reserveSpecial.setEquipmentRelat(3);//负载均衡
                }
            }
            // 添加分组
            String groupNames = String.valueOf(list.get(13));
            if (org.apache.commons.lang3.StringUtils.isNotBlank(groupNames)) {
                List<String> groupNameStr = ListUtils.StringToListStr(groupNames);
                List<Integer> groupIds = specialData.getGroupIds();
                if (CollectionUtils.isEmpty(groupIds)) {
                    groupIds = Lists.newArrayList();
                }
                List<String> groupNameAll = specialData.getGroupNameAll();
                if (CollectionUtils.isEmpty(groupNameAll)) {
                    groupNameAll = Lists.newArrayList();
                }
                List<Group> groupList = orgGroupMap.get(specialData.getOrgId());
                for (String groupName : groupNameStr) {
                    List<Group> groups = CollectionUtils.isEmpty(groupList) ? new ArrayList<>() : groupList.stream().filter(group ->
                            org.apache.commons.lang3.StringUtils.equals(groupName, group.getName())).collect(Collectors.toList());
                    if (CollectionUtils.isEmpty(groups)) {
                        groupNameAll.add(groupName);
                        addGroupName.add(groupName);
                        //处理组织机构分组
                        Set<String> addGroupNameSet = addGroupNameMap.get(specialData.getOrgId());
                        if (!CollectionUtils.isEmpty(addGroupNameSet)) {
                            addGroupNameSet.add(groupName);
                        } else {
                            Set<String> newAddGroupNameSet = new HashSet<>();
                            newAddGroupNameSet.add(groupName);
                            addGroupNameMap.put(specialData.getOrgId(), newAddGroupNameSet);
                        }
                    } else {
                        groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
                    }
                }
                specialData.setGroupIds(groupIds);
                specialData.setGroupNameAll(groupNameAll);

            }
            specialData.setQos(String.valueOf(list.get(14)));
            specialData.setCircuitType(String.valueOf(list.get(15)));
            // 15 备注
            specialData.setRemarks(String.valueOf(list.get(16)));
            if (!shieldAreas) {
                if (list.size() > 17) {
                    specialData.setAddAreasState(true);
                    if (null != list.get(17)) {
                        String provinceAname = list.get(17).toString();
                        ProvincePo provincePoA = getProvinceByName(provinceAname);
                        if (null != provincePoA) {
                            specialData.setProvinceA(provincePoA.getProvinceid());
                        }
                    }
                    if (null != list.get(18) && StringUtils.isNotBlank(specialData.getProvinceA())) {
                        String cityAname = list.get(18).toString();
                        CityPo cityPoA = getCityByName(cityAname, specialData.getProvinceA());
                        if (null != cityPoA) {
                            specialData.setCityA(cityPoA.getCityid());
                        }
                    }
                    if (null != list.get(19) && StringUtils.isNotBlank(specialData.getCityA())) {
                        String areaAname = list.get(19).toString();
                        AreaPo areaPoA = getAreaByName(areaAname, specialData.getCityA());
                        if (null != areaPoA) {
                            specialData.setAreaA(areaPoA.getAreaid());
                        }
                    }
                    if (null != list.get(20)) {
                        String provinceZname = list.get(20).toString();
                        ProvincePo provincePoZ = getProvinceByName(provinceZname);
                        if (null != provincePoZ) {
                            specialData.setProvinceZ(provincePoZ.getProvinceid());
                        }
                    }
                    if (null != list.get(21) && StringUtils.isNotBlank(specialData.getProvinceZ())) {
                        String cityZname = list.get(21).toString();
                        CityPo cityPoZ = getCityByName(cityZname, specialData.getProvinceZ());
                        if (null != cityPoZ) {
                            specialData.setCityZ(cityPoZ.getCityid());
                        }
                    }
                    if (null != list.get(22) && StringUtils.isNotBlank(specialData.getCityZ())) {
                        String areaZname = list.get(22).toString();
                        AreaPo areaPoZ = getAreaByName(areaZname, specialData.getCityZ());
                        if (null != areaPoZ) {
                            specialData.setAreaZ(areaPoZ.getAreaid());
                        }
                    }
                    /*specialData.setProvinceA(String.valueOf(list.get(17)));
                    specialData.setCityA(String.valueOf(list.get(18)));
                    specialData.setAreaA(String.valueOf(list.get(19)));
                    specialData.setProvinceZ(String.valueOf(list.get(20)));
                    specialData.setCityZ(String.valueOf(list.get(21)));
                    specialData.setAreaZ(String.valueOf(list.get(22)));*/
                }
            }
            specialData.setCreateTime(new Date());
            specialData.setUpdateTime(new Date());
            specialData.setDeleteFlag(0);
            specialData.setExcelExportState(true);
            //根据“机构+A端设备IP+A端互联IP+Z端设备IP+Z端互联IP”作为唯一标识作为key,如果存在则修改，不存在则新增
            String devAIp = StringUtils.isNotBlank(specialData.getDevAIp()) ? specialData.getDevAIp() : "";
            String specialAIp = StringUtils.isNotBlank(specialData.getSpecialAIp()) ? specialData.getSpecialAIp() : "";
            String devZIp = StringUtils.isNotBlank(specialData.getDevZIp()) ? specialData.getDevZIp() : "";
            String specialZIp = StringUtils.isNotBlank(specialData.getSpecialZIp()) ? specialData.getSpecialZIp() : "";
            String orgIdAZIpAndIdKey = specialData.getOrgId() + "_" + devAIp + "_" + specialAIp + "_" + devZIp + "_" + specialZIp;
            if (null != orgIdAZIpAndIdMap.get(orgIdAZIpAndIdKey)) {
                SpecialData dbSpecialData = orgIdAZIpAndIdMap.get(orgIdAZIpAndIdKey);
                specialData.setId(dbSpecialData.getId());
                specialData.setBeforeReserveSpecialNum(dbSpecialData.getSpecialNum());
                updateData.add(new SpecialDataSaveObject(specialData, reserveSpecial));
            } else {
                saveData.add(new SpecialDataSaveObject(specialData, reserveSpecial));
            }
        }

        // 添加新的分组
        /*List<Group> groups = null;
        if (!CollectionUtils.isEmpty(addGroupName)) {
            groups = specialDataService.saveGroup(addGroupName, user.getId(), orgId);
        }*/
        List<Group> groups = new ArrayList<>();
        if (!CollectionUtils.isEmpty(addGroupNameMap)) {
            for (Map.Entry<Integer, Set<String>> entry : addGroupNameMap.entrySet()) {
                Integer orgId = entry.getKey();
                Set<String> newAddGroupName = entry.getValue();
                List<Group> dbGroups = specialDataService.saveGroup(newAddGroupName, user.getId(), orgId);
                if (!CollectionUtils.isEmpty(dbGroups)) {
                    groups.addAll(dbGroups);
                }
            }
        }
        if (!CollectionUtils.isEmpty(saveData)) {
            for (SpecialDataSaveObject save : saveData) {
                SpecialData specialData = save.getSpecialData();
                List<String> groupNameAll = specialData.getGroupNameAll();
                if (!CollectionUtils.isEmpty(groupNameAll)) {
                    List<Integer> groupIds = specialData.getGroupIds();
                    if (CollectionUtils.isEmpty(groupIds)) {
                        groupIds = Lists.newArrayList();
                    }
                    for (String groupName : groupNameAll) {
                        List<Group> newGroups = groups.stream().filter(group ->
                                org.apache.commons.lang3.StringUtils.equals(groupName, group.getName())).collect(Collectors.toList());
                        if (!CollectionUtils.isEmpty(newGroups)) {
                            groupIds.addAll(Lists.newArrayList(newGroups.stream().map(Group::getId).collect(Collectors.toSet())));
                        }
                    }
                    specialData.setGroupNameAll(null);
                    specialData.setGroupIds(groupIds);
                }
                specialDataService.save(save.getSpecialData(), save.getReserveSpecial());
            }
        }
        if (!CollectionUtils.isEmpty(updateData)) {
            for (SpecialDataSaveObject update : updateData) {
                SpecialData specialData = update.getSpecialData();
                List<String> groupNameAll = specialData.getGroupNameAll();
                if (!CollectionUtils.isEmpty(groupNameAll)) {
                    List<Integer> groupIds = specialData.getGroupIds();
                    if (CollectionUtils.isEmpty(groupIds)) {
                        groupIds = Lists.newArrayList();
                    }
                    for (String groupName : groupNameAll) {
                        List<Group> newGroups = groups.stream().filter(group ->
                                org.apache.commons.lang3.StringUtils.equals(groupName, group.getName())).collect(Collectors.toList());
                        if (!CollectionUtils.isEmpty(newGroups)) {
                            groupIds.addAll(Lists.newArrayList(newGroups.stream().map(Group::getId).collect(Collectors.toSet())));
                        }
                    }
                    specialData.setGroupNameAll(null);
                    specialData.setGroupIds(groupIds);
                }
                specialDataService.update(update.getSpecialData(), update.getReserveSpecial());
            }
        }
    }

    private List<SpecialData> queryBySpecialNumList(List<List<Object>> excelList) {
        if (CollectionUtils.isEmpty(excelList)) {
            return Collections.EMPTY_LIST;
        }
        List<String> reserveSpecialNumList = new LinkedList<>();
        excelList.parallelStream().forEach(list -> {
            Integer code = EquipmentRelatEnum.code(String.valueOf(list.get(10)));
            if (Objects.nonNull(code) && code != EquipmentRelatEnum.RELAT_NO.code()) {
                String reserveSpecialNum = String.valueOf(list.get(11));
                if (StringUtils.isNotBlank(reserveSpecialNum)) {
                    reserveSpecialNumList.add(reserveSpecialNum);
                }
            }
        });
        List<SpecialData> specialLists = new LinkedList<>();
        if (!CollectionUtils.isEmpty(reserveSpecialNumList)) {
            List<List<String>> lists = Lists.partition(reserveSpecialNumList, FIGURE_500);
            for (List<String> list : lists) {
                List<SpecialData> specialListTemp = specialDataMapper.getListBySpecialNum(list);
                if (!CollectionUtils.isEmpty(specialListTemp)) {
                    specialLists.addAll(specialListTemp);
                }
            }
        }
        return specialLists;
    }

    @Override
    public List<Map<String, Object>> getSnmpRepeat() {
        List<Map<String, Object>> snmpRepeat = specialDataMapper.getSnmpRepeat();
        if (!CollectionUtils.isEmpty(snmpRepeat)) {
            // 转换成用户输入的数据
            snmpRepeat.forEach(dataMap -> {
                dataMap.put("dev_ip", dataMap.getOrDefault("show_dev_ip", ""));
                dataMap.put("src_ip", dataMap.getOrDefault("show_src_ip", ""));
                dataMap.put("peer_ip", dataMap.getOrDefault("show_peer_ip", ""));
                dataMap.put("dest_ip", dataMap.getOrDefault("show_dest_ip", ""));
            });
        }

        return snmpRepeat;
    }

    @Override
    public List<Map<String, Object>> getSnmpTask() {
        return specialDataMapper.getSnmpTask();
    }

    @Override
    public List<Map<String, Object>> getAllOrg() {
        return specialDataMapper.getAllOrg();
    }

    @Override
    public List<Map<String, Object>> getSysDialConfig() {
        return specialDataMapper.getSysDialConfig();
    }

    @Override
    public Integer getOrgByorgId(Integer orgId) {
        return specialDataMapper.getOrgByorgId(orgId);
    }

    @Override
    public List<Map<String, String>> getDialConfig() {
        return specialDataMapper.getDialConfig();
    }

    @Override
    public List<SnmpRepeat> selectListByZip(String specialZIp) {
        List<SnmpRepeat> snmpRepeats = specialDataMapper.selectListByZip(specialZIp);
        if (!CollectionUtils.isEmpty(snmpRepeats)) {
            snmpRepeats.forEach(SnmpRepeat::copyAttribute);
        }
        return snmpRepeats;
    }

    @Override
    public SpecialData getById(Integer id) {
        return specialDataMapper.selectByPrimaryKey(id);
    }

    @Override
    public List<Integer> getSpecialEvent(Integer id) {
        return specialDataMapper.getSpecialEvent(id);
    }


    private static class SpecialDataSaveObject {

        private final SpecialData specialData;
        private final SpecialData reserveSpecial;

        public SpecialDataSaveObject(SpecialData specialData, SpecialData reserveSpecial) {
            this.specialData = specialData;
            this.reserveSpecial = reserveSpecial;
        }

        public SpecialData getSpecialData() {
            return specialData;
        }

        public SpecialData getReserveSpecial() {
            return reserveSpecial;
        }

    }


    @Override
    public void excelExportTemp(User user, List<Integer> ids, SpecialDataQuery specialDataQuery, HttpServletResponse response, Boolean isExportSelect) throws IOException {
        // 是否屏蔽地域
        boolean shieldAreas = internationalizationControlService.isShieldAreas();
        List<String> titleList = specialDataService.getCreateTitleListTemp(shieldAreas);
        if (isExportSelect && CollectionUtils.isEmpty(ids)) {//如果是勾选导出，传值ids为空则导出空表格
            excelFile(response, titleList, new LinkedList<>(), "fileTemplate/specialDataExportTemp.xlsx");
        }
        //查询专线列表数据
        List<SpecialData> specialDataList = specialDataService.getAllList(user, specialDataQuery);
        //查询组织机构数据
        List<Map<String, Object>> orgList = specialDataService.getAllOrg();
        //获取设备信息
        Map<String, Map<String, String>> devMap = getDevMap();
        //获取运营商信息
        Map<String, String> operatorMap = new HashMap<>(10);
        operatorMap.put("0", "");
        List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
        if (!CollectionUtils.isEmpty(internationOperatorList)) {
            for (DataTable dataTable : internationOperatorList) {
                operatorMap.put(dataTable.getValue(), dataTable.getLable());
            }
        }
        //获取设备厂商信息
        Map<Integer, String> deviceFactoryMap = new HashMap<>(10);
        List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
        if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
            deviceFactoryMap = deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName));
        }
        List<List<Object>> excleList = new LinkedList<>();
        int serialNum = 1;
        for (SpecialData specialData : specialDataList) {

//            specialData.setDownstreamBandwidth(DataUnitUtils.conversionBandwidthUnit(specialData.getDownstreamBandwidth()));
//            specialData.setUpstreamBandwidth(DataUnitUtils.conversionBandwidthUnit(specialData.getUpstreamBandwidth()));

            //是否是导出勾选的，如果是则通过ids过滤
            if (isExportSelect) {
                if (!ids.contains(specialData.getId())) {
                    continue;
                }
            }
            List<Object> list = new LinkedList<>();
            list.add(serialNum);//序号
            list.add(specialData.getSpecialNum());//专线编号
            list.add(specialData.getName());//专线名称
            String orgName = "";
            for (Map<String, Object> map : orgList) {
                int id = Integer.valueOf(String.valueOf(map.get("id")));
                if (specialData.getOrgId() == null) {
                    continue;
                }
                if (id == specialData.getOrgId()) {
                    orgName = String.valueOf(map.get("org_name"));
                }
            }
            list.add(orgName);//机构
            //运营商
            if (Objects.isNull(specialData.getOperator())) {
                list.add("");
            } else {
                String defaultOperator = operatorMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
                list.add(operatorMap.getOrDefault(String.valueOf(specialData.getOperator()), defaultOperator));
            }
            Map<String, String> aMap = devMap.get(specialData.getSpecialAIp());
            Map<String, String> zMap = devMap.get(specialData.getSpecialZIp());
            list.add(specialData.getDevAIp());// A端设备ip
            list.add(specialData.getSpecialAIp());//A端互联IP
            list.add(specialData.getDevZIp());// Z端设备ip
            list.add(specialData.getSpecialZIp());//Z端互联IP
            list.add(specialData.getUpstreamBandwidth());//上行带宽
            list.add(specialData.getDownstreamBandwidth());//下行带宽
            list.add(specialData.getEquipmentRelat() != null ? EquipmentRelatEnum.lable(specialData.getEquipmentRelat()) : "");//主备关系
            list.add(specialData.getReserveSpecialNum());//关联主备编号
            // 分组
            list.add(specialData.getGroupNames());//分组
            list.add(specialData.getQos());//qos
            list.add(org.apache.commons.lang3.StringUtils.isNotBlank(specialData.getCircuitType()) ? specialData.getCircuitType() : "");//电路类型

            list.add(specialData.getRemarks());//备注
            if (!shieldAreas) {//是否屏蔽地区
                handleShowProvincesCitiesDistricts(specialData.getProvinceA(), specialData.getCityA(), specialData.getAreaA(), list);
                handleShowProvincesCitiesDistricts(specialData.getProvinceZ(), specialData.getCityZ(), specialData.getAreaZ(), list);
            }
            // A端设备名
            list.add(aMap == null ? "" : aMap.get("dev"));
            // Z端设备名
            list.add(zMap == null ? "" : zMap.get("dev"));
            // A端设备厂商
            list.add(aMap == null ? "" : org.apache.commons.lang3.StringUtils.isBlank(aMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(aMap.get("factory")), ""));
            // Z端设备厂商
            list.add(zMap == null ? "" : org.apache.commons.lang3.StringUtils.isBlank(zMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(zMap.get("factory")), ""));
            // A端端口号
            list.add(aMap == null ? "" : aMap.get("port"));
            // Z端端口号
            list.add(zMap == null ? "" : zMap.get("port"));
            //标识任务
            if (org.apache.commons.lang3.StringUtils.isNotEmpty(specialData.getSnmpRepeatCode()) || org.apache.commons.lang3.StringUtils.isNotEmpty(specialData.getDisplayId())) {
                String code = org.apache.commons.lang3.StringUtils.isNotEmpty(specialData.getSnmpRepeatCode()) ? specialData.getSnmpRepeatCode() + localeMessage.getMessage("specialdata.relay") : specialData.getDisplayId() + localeMessage.getMessage("specialdata.DialTest");
                list.add(code);
            } else {
                list.add("");
            }
            //检测状态
            if (specialData.getRunState() != null) {
                list.add(specialData.getRunState() == 1 ? localeMessage.getMessage("backup.normal") : (specialData.getRunState() == 2 ? localeMessage.getMessage("alarmList.Deterioration") : specialData.getRunState() == 3 ? localeMessage.getMessage("alarmList.interrupt") : ""));
            } else {
                if (specialData.getState() == 1) {
                    list.add(localeMessage.getMessage("backup.normal"));
                } else {
                    list.add(localeMessage.getMessage("probeTask.unknown"));
                }
            }
            excleList.add(list);
            serialNum++;
        }
        excelFile(response, titleList, excleList, "fileTemplate/specialDataExportTemp.xlsx");
    }

    /**
     * 处理省市区回显问题
     *
     * @param provinceId
     * @param cityId
     * @param areaId
     * @param list
     */
    private void handleShowProvincesCitiesDistricts(String provinceId, String cityId, String areaId, List<Object> list) {
        if (StringUtils.isNotBlank(provinceId)) {
            ProvincePo aProvice = specialDataMapper.getByProvinceId(provinceId);
            if (null != aProvice) {
                list.add(aProvice.getProvince());
            } else {
                list.add("");
            }
            if (StringUtils.isNotBlank(cityId)) {
                CityPo aCity = specialDataMapper.getByCityId(cityId);
                if (null != aCity) {
                    list.add(aCity.getCity());
                } else {
                    list.add("");
                }
                if (StringUtils.isNotBlank(areaId)) {
                    AreaPo aAreaPo = specialDataMapper.getByAreaId(areaId);
                    if (null != aAreaPo) {
                        list.add(aAreaPo.getArea());
                    } else {
                        list.add("");
                    }
                } else {
                    list.add("");
                }
            } else {
                list.add("");
                list.add("");
            }
        } else {
            list.add("");
            list.add("");
            list.add("");
        }
    }

    public Map<String, Map<String, String>> getDevMap() {
        List<Map<String, Object>> snmpRepeatList = specialDataService.getSnmpRepeat();
        Map<String, Map<String, String>> map = new HashMap<>(12);
        for (Map<String, Object> snmpRepeat : snmpRepeatList) {
            Map<String, String> devInfo = new HashMap<>(12);
            devInfo.put("ip", objectCastString(snmpRepeat, "src_ip"));
            devInfo.put("dev_ip", objectCastString(snmpRepeat, "dev_ip"));
            devInfo.put("dev", objectCastString(snmpRepeat, "dev_name"));
            devInfo.put("name", objectCastString(snmpRepeat, "src_name"));
            devInfo.put("factory", objectCastString(snmpRepeat, "dev_factory"));
            devInfo.put("port", objectCastString(snmpRepeat, "dev_port"));
            this.setDevMap(map, devInfo);

            Map<String, String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip", objectCastString(snmpRepeat, "dest_ip"));
            peerInfo.put("dev_ip", objectCastString(snmpRepeat, "peer_ip"));
            peerInfo.put("dev", objectCastString(snmpRepeat, "peer_name"));
            peerInfo.put("name", objectCastString(snmpRepeat, "dest_name"));
            peerInfo.put("factory", objectCastString(snmpRepeat, "peer_factory"));
            peerInfo.put("port", objectCastString(snmpRepeat, "peer_port"));
            this.setDevMap(map, peerInfo);
        }
        List<Map<String, String>> dialconfigList = specialDataService.getDialConfig();
        for (Map<String, String> sysDialConfig : dialconfigList) {
            if (Objects.isNull(sysDialConfig)) {
                continue;
            }
            this.setDevMap(map, sysDialConfig);
        }
        return map;
    }

    private void setDevMap(Map<String, Map<String, String>> devMap, Map<String, String> devInfo) {
        Map<String, String> dev = null;
        if (CollectionUtils.isEmpty(devMap)) {
            dev = new HashMap<>(12);
        } else {
            dev = devMap.get(org.apache.commons.lang3.StringUtils.defaultIfBlank(devInfo.get("ip"), ""));
        }
        if (dev == null) {
            dev = new HashMap<>(12);
        }
        if (org.apache.commons.lang3.StringUtils.isEmpty(dev.get(DEV_IP2))) {
            dev.put(DEV_IP2, org.apache.commons.lang3.StringUtils.isEmpty(devInfo.get(DEV_IP2)) ? "" : devInfo.get(DEV_IP2));
        }
        if (org.apache.commons.lang3.StringUtils.isEmpty(dev.get(DEV))) {
            dev.put(DEV, org.apache.commons.lang3.StringUtils.isEmpty(devInfo.get(DEV)) ? "" : devInfo.get(DEV));
        }
        if (org.apache.commons.lang3.StringUtils.isEmpty(dev.get(NAME))) {
            dev.put(NAME, org.apache.commons.lang3.StringUtils.isEmpty(devInfo.get(NAME)) ? "" : devInfo.get(NAME));
        }
        if (org.apache.commons.lang3.StringUtils.isEmpty(dev.get(FACTORY))) {
            dev.put(FACTORY, org.apache.commons.lang3.StringUtils.isEmpty(devInfo.get(FACTORY)) ? "" : devInfo.get(FACTORY));
        }
        if (org.apache.commons.lang3.StringUtils.isEmpty(dev.get(PORT1))) {
            dev.put(PORT1, org.apache.commons.lang3.StringUtils.isEmpty(devInfo.get(PORT1)) ? "" : devInfo.get(PORT1));
        }
        devMap.put(devInfo.get("ip"), dev);
    }

    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }

    private String objectCastString(Map<String, Object> source, String key) {
        if (source == null) {
            return "";
        }
        return source.get(key) == null ? "" : source.get(key).toString();
    }

}
