package com.wdkj.plugs.flowAnalysis.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.core.uid.UidGenerator;
import com.wdkj.plugs.flowAnalysis.dao.click.FlowAnalysisClickDao;
import com.wdkj.plugs.flowAnalysis.dao.click.IApplicationMappingExpandedMapper;
import com.wdkj.plugs.flowAnalysis.dao.click.IApplicationMappingMapper;
import com.wdkj.plugs.flowAnalysis.dao.mysql.FlowAnalysisDao;
import com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedExportExcelService;
import com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedServer;
import com.wdkj.plugs.model.bo.FlowAnalysisFlowQuery;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.po.sflow.ApplicationMapping;
import com.wdkj.plugs.model.po.sflow.ApplicationMappingExpanded;
import com.wdkj.plugs.model.vo.SflowDataVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.string.StringUtils;
import org.bouncycastle.util.IPAddress;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.InputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_62;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/26
 * 描述：
 */
@Service
public class ApplicationMappingExpandedServerImpl implements IApplicationMappingExpandedServer {


    private static Logger logger = LoggerFactory.getLogger(ApplicationMappingExpandedServerImpl.class);

    @Resource
    private IApplicationMappingExpandedMapper applicationMappingExpandedMapper;
    @Resource
    private IApplicationMappingMapper applicationMappingMapper;
    @Resource
    private LocaleMessage localeMessage;
    @Resource
    private IApplicationMappingExpandedExportExcelService applicationMappingExpandedExportExcelService;
    @Resource
    private UidGenerator uidGenerator;
    @Autowired
    private FlowAnalysisDao flowAnalysisDao;

    @Autowired
    private FlowAnalysisClickDao flowAnalysisClickDao;

    @Override
    public PageList<ApplicationMapping> page(ApplicationMappingExpandedQuery query) {
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<ApplicationMapping> list = applicationMappingMapper.selectBySelective(query, pageBounds);
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(applicationMapping -> {
                applicationMapping.setPort(Objects.isNull(applicationMapping.getPort()) || applicationMapping.getPort() == 0 ? null : applicationMapping.getPort());
            });
        }
        return list;
    }

    @Override
    public List<ApplicationMapping> selectAll(ApplicationMappingExpandedQuery query) {
        return applicationMappingMapper.selectAllBySelective(query);
    }

    private Long getUuid() {
        Long uid = uidGenerator.uid();
        return uid;
//        return UUID.fastUUID().toString().replaceAll("-", "");
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(ApplicationMapping mappingExpanded) {
        validMappingUniqueness(mappingExpanded);
        boolean b = applicationMappingExpandedExportExcelService.validMappingIp(mappingExpanded.getIp());
        if (!b) {
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }
        // 设置ID数据
        mappingExpanded.setDbId(getUuid());
        mappingExpanded.setId(String.valueOf(mappingExpanded.getDbId()));
        mappingExpanded.setCreateTs(DateUtil.getNowTime());
        handleMapping(mappingExpanded);
        applicationMappingMapper.insert(mappingExpanded);
        if (!CollectionUtils.isEmpty(mappingExpanded.getMappingExpandeds())) {
            applicationMappingExpandedMapper.batchInsert(mappingExpanded.getMappingExpandeds());
        }
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(ApplicationMapping mappingExpanded) {
        validMappingUniqueness(mappingExpanded);
        boolean b = applicationMappingExpandedExportExcelService.validMappingIp(mappingExpanded.getIp());
        if (!b) {
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }
        // 设置ID
        mappingExpanded.setDbId(Long.valueOf(mappingExpanded.getId()));
        // 设置创建时间
        mappingExpanded.setCreateTs(DateUtil.getNowTime());
        // 由于clickhuse 不支持更新操作，只有先删除原来的数据，在更新成信息的数据
        applicationMappingMapper.deleteByPrimaryKey(Lists.newArrayList(mappingExpanded.getId()));
        applicationMappingMapper.insert(mappingExpanded);
        // 梳理数据
        handleMapping(mappingExpanded);
        // 先删除数据
        ApplicationMappingExpandedQuery query = new ApplicationMappingExpandedQuery();
        query.setParentId(mappingExpanded.getId());
        applicationMappingExpandedMapper.deleteBySelective(query);
        // 然后
        if (!CollectionUtils.isEmpty(mappingExpanded.getMappingExpandeds())) {
            applicationMappingExpandedMapper.batchInsert(mappingExpanded.getMappingExpandeds());
        }
    }


    /***
     *   验证唯一性
     * @author zxq(956607644 @ qq.com)
     * @date 2024/12/27 17:56
     * @param mappingExpanded
     * @return void
     */
    public void validMappingUniqueness(ApplicationMapping mappingExpanded) {
        // 验证 唯一性
        ApplicationMappingExpandedQuery query = new ApplicationMappingExpandedQuery();
        query.setIp(mappingExpanded.getIp());
        query.setPort(mappingExpanded.getPort());
        query.setName(mappingExpanded.getName());
//        query.setOrgId(mappingExpanded.getOrgId());
        if (StringUtils.isNotBlank(mappingExpanded.getId())) {
            query.setIdNotEq(mappingExpanded.getId());
        }
        int exists = applicationMappingMapper.countBySelective(query);
        if (exists > 0) {
            // 应用已存在
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.exists.error"));
        }

        // 先处理数据
        handleMapping(mappingExpanded);

        // 判断IP是否输入重复了
        validDuplicateIpMapping(mappingExpanded);

        // 判断相交和重复 要加上机构的查询（判断数据库中是否有存在的记录）
        // 判断数据中是否重复
        ApplicationMappingExpandedQuery query2 = new ApplicationMappingExpandedQuery();
//        query2.setOrgId(mappingExpanded.getOrgId());
        if (StringUtils.isNotBlank(mappingExpanded.getId())) {
            query2.setIdNotEq(mappingExpanded.getId());
        }
        List<ApplicationMapping> mappingList = applicationMappingMapper.selectAllBySelective(query2);
        if (CollectionUtils.isEmpty(mappingList)) {
            return;
        }
        List<ApplicationMappingExpanded> applicationMappingExpandeds = new ArrayList<>(mappingList.size());
        for (ApplicationMapping mapping : mappingList) {
            handleMapping(mapping);
            applicationMappingExpandeds.addAll(mapping.getMappingExpandeds());
        }

        List<ApplicationMappingExpanded> mappingExpandedList = mappingExpanded.getMappingExpandeds();
        // 判断是否交叉
        for (ApplicationMappingExpanded expanded : mappingExpandedList) {
            for (ApplicationMappingExpanded applicationMappingExpanded : applicationMappingExpandeds) {
                // 如果网段不一致，就直接跳过
                if (!StringUtils.equals(expanded.getIpPrefix(), applicationMappingExpanded.getIpPrefix())) {
                    continue;
                }
                String ip1 = expanded.getStartIp() + "-" + expanded.getEndIp();
                String ip2 = applicationMappingExpanded.getStartIp() + "-" + applicationMappingExpanded.getEndIp();
                // 端口相同，IP 相交
                if (IpVerify.ipRange1IntersectIpRange(ip1, ip2) && Objects.equals(expanded.getPort(), applicationMappingExpanded.getPort())) {
                    throw new RuntimeException(localeMessage.getMessage("deviceDiscover.TISOWTISOER"));
                }
            }
        }
    }

    public void validDuplicateIpMapping(ApplicationMapping mappingExpanded) {

        String errorMsg = validDuplicateIpMappingToError(mappingExpanded);
        if (StringUtils.isNotBlank(errorMsg)) {
            throw new RuntimeException(errorMsg);
        }

    }

    @Override
    public String validDuplicateIpMappingToError(ApplicationMapping mappingExpanded) {

        List<ApplicationMappingExpanded> mappingExpandedList = mappingExpanded.getMappingExpandeds();

        // 判断是否存在重复添加的IP
        Long duplicateState = mappingExpandedList.stream()
                .collect(Collectors.groupingBy(ApplicationMappingExpanded::getIp, Collectors.counting()))
                .values().stream().filter(count -> count > BaseConstant.FIGURE_1).findFirst().orElse(null);

        if (Objects.nonNull(duplicateState)) {
            // 应用IP填写重复
            return localeMessage.getMessage("applicationMapping.ip.repeat.error");
        }

        int size = mappingExpandedList.size();
        // 判断两个网段是否包含了
        for (int i = 0; i < size; i++) {
            ApplicationMappingExpanded expanded = mappingExpandedList.get(i);

            for (int j = 0; j < size; j++) {
                ApplicationMappingExpanded applicationMappingExpanded = mappingExpandedList.get(j);
                // 如果网段不一致，就直接跳过
                if (!StringUtils.equals(expanded.getIpPrefix(), applicationMappingExpanded.getIpPrefix())) {
                    continue;
                }
                if (StringUtils.equals(expanded.getId(), applicationMappingExpanded.getId())) {
                    continue;
                }
                String ip1 = expanded.getStartIp() + "-" + expanded.getEndIp();
                String ip2 = applicationMappingExpanded.getStartIp() + "-" + applicationMappingExpanded.getEndIp();
                // 端口相同，IP 相交
                if (IpVerify.ipRange1IntersectIpRange(ip1, ip2) && Objects.equals(expanded.getPort(), applicationMappingExpanded.getPort())) {
                    return localeMessage.getMessage("deviceDiscover.TISOWTISOER");
                }
            }
        }

        return "";

    }

    @Override
    public void handleMapping(ApplicationMapping mappingExpanded) {
        String ip = mappingExpanded.getIp();
        if (StringUtils.isBlank(ip)) {
            return;
        }
        String[] ipArray = StringUtils.split(ip, BaseConstant.COMMA);
        // 格式：10.0.0.1,192.168.1.100-200
        List<ApplicationMappingExpanded> expandedLIst = new ArrayList<>(50);
        for (String ipStr : ipArray) {
            ApplicationMappingExpanded expanded = null;
            // 是否是IPv4
            if (IPAddress.isValidIPv4(ipStr)) {
                expanded = handleIpv4(ipStr);
            } else if (IPAddress.isValidIPv6(ipStr)) {
                // 是否IPv6
                expanded = handleIpv6(ipStr);
            } else {
                // - 线分隔的段
                expanded = handleIpSegment(ipStr);
            }
            expanded.setDbId(getUuid());
            expanded.setId(String.valueOf(expanded.getDbId()));
            expanded.setCreateTs(DateUtil.getNowTime());
            expanded.setOrgId(mappingExpanded.getOrgId());
            expanded.setPort(mappingExpanded.getPort());
            expanded.setName(mappingExpanded.getName());
            expanded.setParentId(mappingExpanded.getId());
            expandedLIst.add(expanded);
        }
        // 设置最大值
        mappingExpanded.setMappingExpandeds(expandedLIst);
    }


    private ApplicationMappingExpanded handleIpSegment(String ipStr) {
        String[] ipSegmentArray = StringUtils.split(ipStr, BaseConstant.COLON_SEPARATOR_2);
        if (ipSegmentArray == null || ipSegmentArray.length != 2) {
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }

        ApplicationMappingExpanded expanded = null;
        // Ip地址
        String ipSegment = ipSegmentArray[0];
        String ipSegmentMaxStr = ipSegmentArray[1];
        // Ip 段最大值
        Integer ipSegmentMax = 0;
        // Ipv4
        if (IpVerify.verifyIPv4(ipSegment)) {
            expanded = handleIpv4(ipSegment);
            ipSegmentMax = handleIpSegment(ipSegmentMaxStr, true);
        } else if (IpVerify.verifyIPv6(ipSegment)) {
            // 是否IPv6
            expanded = handleIpv6(ipSegment);
            ipSegmentMax = handleIpSegment(ipSegmentMaxStr, false);
        } else {
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }
        // 判断最大值不能大于ip端的最大值
        if (expanded.getIpSegmentMax() > ipSegmentMax) {
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }
        // 替换IP最小值
        expanded.setLastIpMin(expanded.getIpSegmentMax());
        // 重新设置IP最大值
        expanded.setLastIpMax(ipSegmentMax);

        String get = IpVerify.verifyIPv4(ipSegment) ? "." : ":";
        expanded.setStartIp(expanded.getIpPrefix() + get + expanded.getLastIpMin());
        expanded.setEndIp(expanded.getIpPrefix() + get + expanded.getLastIpMax());


        return expanded;
    }


    private Integer handleIpSegment(String ipSegmentMax, boolean ipv4State) {
        try {
            Integer result = null, maxValue = 255;
            if (ipv4State) {
                result = Integer.valueOf(ipSegmentMax);
            } else {
                maxValue = 65535;
                result = Integer.valueOf(ipSegmentMax, 16);
            }
            if (result < 1 || result > maxValue) {
                throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
            }
            return result;
        } catch (Exception e) {
            logger.error("IP端输入有错", e);
            throw new RuntimeException(localeMessage.getMessage("applicationMapping.ip.error"));
        }
    }


    private ApplicationMappingExpanded handleIpv4(String ip) {
        ApplicationMappingExpanded expanded = new ApplicationMappingExpanded();
        expanded.setIp(ip);
        String[] ipv4Str = StringUtils.split(ip, BaseConstant.SPLIT_STOP);
        expanded.setIpPrefix(StringUtils.join(convertIp(ipv4Str), "."));
        expanded.setLastIpMin(Integer.valueOf(ipv4Str[ipv4Str.length - 1]));
        expanded.setLastIpMax(expanded.getLastIpMin());
        expanded.setIpSegmentMax(expanded.getLastIpMax());
//        expanded.setStartIp(expanded.getIpPrefix() + "." + expanded.getLastIpMin());
        expanded.setStartIp(expanded.getIpPrefix() + "." + expanded.getLastIpMax());
        expanded.setEndIp(expanded.getIpPrefix() + "." + expanded.getLastIpMax());
        return expanded;
    }

    private String[] convertIp(String[] ipStr) {
        String[] newIpStr = new String[ipStr.length - 1];
        for (int i = 0; i < ipStr.length - 1; i++) {
            newIpStr[i] = ipStr[i];
        }
        return newIpStr;
    }


    private ApplicationMappingExpanded handleIpv6(String ip) {

        String fullIP = IpVerify.getFullIPv6(ip, false);
        ApplicationMappingExpanded expanded = new ApplicationMappingExpanded();
        expanded.setIp(ip);
        String[] ipv6Str = StringUtils.split(fullIP, BaseConstant.COLON);
        expanded.setIpPrefix(StringUtils.join(convertIp(ipv6Str), ":"));
        expanded.setLastIpMin(Integer.valueOf(ipv6Str[ipv6Str.length - 1], 16));
        expanded.setLastIpMax(expanded.getLastIpMin());
        expanded.setIpSegmentMax(expanded.getLastIpMax());
//        expanded.setStartIp(expanded.getIpPrefix() + ":" + expanded.getLastIpMin());
        expanded.setStartIp(expanded.getIpPrefix() + ":" + expanded.getLastIpMax());
        expanded.setEndIp(expanded.getIpPrefix() + ":" + expanded.getLastIpMax());
        return expanded;
    }

    @Override
    public ApplicationMapping getById(String id) {
        return applicationMappingMapper.selectByPrimaryKey(id);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<String> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            return;
        }
        applicationMappingMapper.deleteByPrimaryKey(ids);
        ApplicationMappingExpandedQuery query = new ApplicationMappingExpandedQuery();
        query.setParentIds(ids);
        applicationMappingExpandedMapper.deleteBySelective(query);
    }

    @Override
    public void exportSelectData(HttpServletResponse response, ApplicationMappingExpandedQuery query, User user) {
        applicationMappingExpandedExportExcelService.exportSelectData(response, user, query);
    }

    @Override
    public void exportAllData(HttpServletResponse response, ApplicationMappingExpandedQuery query, User user) {
        applicationMappingExpandedExportExcelService.exportAllData(response, user, query);
    }


    @Override
    public void download(HttpServletResponse response) {
        applicationMappingExpandedExportExcelService.download(response);
    }

    @Override
    public VExcel readExcel(MultipartFile file, User user, HttpServletRequest request, List<Integer> orgIds) throws Exception {

        InputStream inputStream = file.getInputStream();
        //解析excel数据
        List<List<Object>> excelList = applicationMappingExpandedExportExcelService.getExcelList(inputStream);
        //获取表头
        List<Object> title = excelList.get(1);
        //移除表头
        excelList.remove(0);
        excelList.remove(0);
        //补全空数据
        excelList = makeUp(title, excelList);
        if (CollectionUtils.isEmpty(excelList)) {
            throw new RuntimeException(localeMessage.getMessage("common.TFCIEPUTFA"));
        }
        return applicationMappingExpandedExportExcelService.readExcel(user, title, excelList, orgIds);
    }


    private List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0; i < excelList.size(); i++) {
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
                    list.set(j, String.valueOf(obj));
                }
                //清空空数据
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));

        return excelList;
    }

    @Override
    public void repeatExcelExport(HttpServletResponse response, String jsonStr) {
        JSONObject jsonObject = JSON.parseObject(jsonStr);
        VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
        applicationMappingExpandedExportExcelService.repeatExcelExport(response, excelPojo);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adds(List<List<Object>> excelList, HttpServletRequest request, User user) {
        if (CollectionUtils.isEmpty(excelList)) {
            return;
        }
        // 序号,应用名称，端口，ip
        List<ApplicationMapping> addMappings = new ArrayList<>(excelList.size());
        List<ApplicationMappingExpanded> expandedList = new ArrayList<>(excelList.size() * 2);
        for (List<Object> list : excelList) {
            ApplicationMapping mapping = new ApplicationMapping();
            // 设置ID
            mapping.setDbId(getUuid());
            mapping.setId(String.valueOf(mapping.getDbId()));
            // 设置时间
            mapping.setCreateTs(DateUtil.getNowTime());
            //机构
            mapping.setOrgId(user.getOrgId());
            mapping.setName(StringUtils.defaultIfBlank(list.get(1).toString(), null));
            mapping.setIp(StringUtils.defaultIfBlank(list.get(3).toString(), null));
            Object postVal = list.get(2);
            if (Objects.nonNull(postVal) && StringUtils.isNotBlank(postVal.toString())) {
                mapping.setPort(Integer.valueOf(postVal.toString()));
            }
            // 处理数据
            handleMapping(mapping);
            addMappings.add(mapping);
            // 存入子节点元素
            if (!CollectionUtils.isEmpty(mapping.getMappingExpandeds())) {
                expandedList.addAll(mapping.getMappingExpandeds());

            }
        }

        // 这里插入数据
        if (!CollectionUtils.isEmpty(addMappings)) {
            applicationMappingMapper.batchInsert(addMappings);
        }
        if (!CollectionUtils.isEmpty(expandedList)) {
            applicationMappingExpandedMapper.batchInsert(expandedList);
        }


    }

    @Override
    public Result<?> checkIsExistData(List<Integer> orgIds, List<String> applyIds) {
        List<Integer> devIds = flowAnalysisDao.findDeviceIds(orgIds);
        for (Integer deviceId:devIds) {
            String tableName = DynamicTableContext.genSflowDataTableName(deviceId);
            SflowDataVo sflowDataVo = flowAnalysisClickDao.getExistSflowDataApply(tableName,deviceId,applyIds);
            if(null != sflowDataVo){
                return new Result<>(MessageEnum.PARAMETER_ERROR,localeMessage.getMessage("flowanalysis.existMatchData"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }
}
