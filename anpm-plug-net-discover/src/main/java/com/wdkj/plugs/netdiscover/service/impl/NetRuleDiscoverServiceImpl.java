package com.wdkj.plugs.netdiscover.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.model.bo.NetRuleDiscoverQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.NetRuleDiscover;
import com.wdkj.plugs.model.po.NetRuleDiscoverDelete;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.NetRuleDiscoverResult;
import com.wdkj.plugs.netdiscover.dao.mysql.NetRuleDiscoverDao;
import com.wdkj.plugs.netdiscover.service.INetRuleDiscoverService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author xiewenjie
 * @date 2022/4/25  14:16
 */
@Service
public class NetRuleDiscoverServiceImpl implements INetRuleDiscoverService {
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private NetRuleDiscoverDao netRuleDiscoverDao;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Resource
    private IOrgQueryService orgQueryService;

    @Resource
    private IDataTableQueryService dataTableQueryService;


    @Override
    public Result<?> add(NetRuleDiscover netRuleDiscover) {
        Result<?> result = check(netRuleDiscover);
        if (result.getCode() == FIGURE_2) {
            return result;
        }
        netRuleDiscover.setIsExcute(1);
        netRuleDiscover.setStatus(0);
        netRuleDiscover.setCreateTime(new Date());
        if (IpVerify.verifyIPv6(netRuleDiscover.getStartIp())) {
            netRuleDiscover.setShowStartIp(netRuleDiscover.getStartIp());
            netRuleDiscover.setStartIp(IpVerify.getShortIPv6(netRuleDiscover.getStartIp()));
        } else {
            netRuleDiscover.setShowStartIp(netRuleDiscover.getStartIp());
        }
        if (IpVerify.verifyIPv6(netRuleDiscover.getEndIp())) {
            netRuleDiscover.setShowEndIp(netRuleDiscover.getEndIp());
            netRuleDiscover.setEndIp(IpVerify.getShortIPv6(netRuleDiscover.getEndIp()));
        } else {
            netRuleDiscover.setShowEndIp(netRuleDiscover.getEndIp());
        }
        netRuleDiscoverDao.insert(netRuleDiscover);
        LogContent data = new LogContent();
        data.setId(netRuleDiscover.getId() != null ? String.valueOf(netRuleDiscover.getId()) : "");
        data.setName(netRuleDiscover.getName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 新增修改参数数据验证
     *
     * @param netRuleDiscover
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> validationFlag(NetRuleDiscover netRuleDiscover, boolean statusFlag, User user) {
        ResultCk result;
        if (netRuleDiscover.getOrgId() == null) {
            netRuleDiscover.setOrgId(user.getOrgId());
        }
        netRuleDiscover.setCreatorId(user.getId());

        String error = CheckParamsUtils.nullFilter(netRuleDiscover.getOrgId(), localeMessage.getMessage("alarmDegradationPath.mechanism"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL.code(), error);
        }
        Org org = orgQueryService.findOrgById(netRuleDiscover.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("checkoutReport.PETCO"));
        }


        if (StringUtils.isBlank(netRuleDiscover.getName())) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PleaseEnterA"));
        }
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        if (languageEnum.getCode() == 2) {
            error = CheckParamsUtils.sqlOrHtmlFilterContainsSpecialChars(netRuleDiscover.getName(), localeMessage.getMessage("netDiscover.RuleName"), 50);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL.code(), error);
            }
        } else {
            error = CheckParamsUtils.sqlOrHtmlFilter(netRuleDiscover.getName(), localeMessage.getMessage("netDiscover.RuleName"), 50);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL.code(), error);
            }
        }
        if (StringUtils.isBlank(netRuleDiscover.getGetherCode())) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETC"));
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netRuleDiscover.getGetherCode(), localeMessage.getMessage("deviceDiscover.Collector"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL.code(), error);
        }

        if (StringUtils.isBlank(netRuleDiscover.getStartIp())) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETSIA"));
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netRuleDiscover.getStartIp(), localeMessage.getMessage("netDiscover.startIp"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL.code(), error);
        }

        if (!checkIp(netRuleDiscover.getStartIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCSIA"));
        }

        if (StringUtils.isBlank(netRuleDiscover.getEndIp())) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETESI"));
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netRuleDiscover.getEndIp(), localeMessage.getMessage("netDiscover.endSegmentIp"));
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL.code(), error);
        }

        if (!checkIp(netRuleDiscover.getEndIp())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("netDiscover.PETCESI"));
        }


        if (null == netRuleDiscover.getIntervalTime()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PEDI"));
        }

        // 判断是不是正整数
        if (netRuleDiscover.getIntervalTime() < 1 || netRuleDiscover.getIntervalTime() > FIGURE_100) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TDIOAI1"));
        }

        if (StringUtils.isNotEmpty(netRuleDiscover.getDescribe())) {
            if (netRuleDiscover.getDescribe().length() > FIGURE_200) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.DOA0C"));
            }
        }

        // 1表示创建任务，则校验必填参数
        if (null == netRuleDiscover.getCreateTaskFlag()) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PECWTCAT"));
        }
        if (netRuleDiscover.getCreateTaskFlag() < 0 || netRuleDiscover.getCreateTaskFlag() > 1) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PECWTCAT"));
        }
        if (netRuleDiscover.getCreateTaskFlag() == 1) {


            if (StringUtils.isNotBlank(netRuleDiscover.getGroupId())) {

                String groupId = netRuleDiscover.getGroupId();
                String[] groupIds = groupId.split(",");
                List<Group> groups = netRuleDiscoverDao.findGroupById(Lists.newArrayList(groupIds));
                for (String gid : groupIds) {
                    Integer grpId = Integer.valueOf(gid);
                    if (grpId < 0) {
                        return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETCG"));
                    }

                    Group gp = groups.stream().filter(group -> {
                        return grpId.equals(group.getId());
                    }).findFirst().orElse(null);
                    if (gp == null) {
                        return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETCG"));
                    }
                }
            }

            if (null == netRuleDiscover.getMaintainLevel()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETOAML"));
            }
            List<DataTable> codeTableList = netRuleDiscoverDao.getCodeTableListByKey("maintainLevel");
            boolean isExistMaintainLevel = false;
            if (!codeTableList.isEmpty()) {
                for (DataTable codeTable : codeTableList) {
                    if ((String.valueOf(netRuleDiscover.getMaintainLevel())).equals(codeTable.getValue())) {
                        isExistMaintainLevel = true;
                        break;
                    }
                }
            }
            if (!isExistMaintainLevel) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCOAML"));
            }
            if (null == netRuleDiscover.getDeviceType() && null == netRuleDiscover.getLastDeviceType()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.STASUNTCBEATST"));
            }

            if (StringUtils.isBlank(netRuleDiscover.getDeviceType()) &&
                    StringUtils.isBlank(netRuleDiscover.getLastDeviceType())) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PEDTOSTD"));
            }

            //
//            List<DataTable> codeTableNetDeviceTypes = netRuleDiscoverDao.getCodeTableListByKey("netDeviceType");
            List<DataTable> codeTableNetDeviceTypes = dataTableQueryService.findDeviceTypeList();
            if (StringUtils.isNotBlank(netRuleDiscover.getDeviceType())) {
                if (null != codeTableNetDeviceTypes && codeTableNetDeviceTypes.size() > 0) {
                    List<String> deviceTypeList = Arrays.asList(netRuleDiscover.getDeviceType().split(","));
                    List<String> codeTableNetDeviceTypeList = codeTableNetDeviceTypes.stream().map(m -> m.getValue()).sorted().collect(Collectors.toList());
                    deviceTypeList = deviceTypeList.stream().sorted().collect(Collectors.toList());
                    boolean isExistDeviceType = false;
                    if (codeTableNetDeviceTypeList.containsAll(deviceTypeList)) {
                        isExistDeviceType = true;
                    }
                    if (!isExistDeviceType) {
                        return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETCDT"));
                    }
                }
            }
            if (StringUtils.isNotBlank(netRuleDiscover.getLastDeviceType())) {
                if (null != codeTableNetDeviceTypes && codeTableNetDeviceTypes.size() > 0) {
                    List<String> lastDeviceTypeList = Arrays.asList(netRuleDiscover.getLastDeviceType().split(","));
                    List<String> codeTableNetDeviceTypeList = codeTableNetDeviceTypes.stream().map(m -> m.getValue()).sorted().collect(Collectors.toList());
                    lastDeviceTypeList = lastDeviceTypeList.stream().sorted().collect(Collectors.toList());
                    boolean isExistLastDeviceType = false;
                    if (codeTableNetDeviceTypeList.containsAll(lastDeviceTypeList)) {
                        isExistLastDeviceType = true;
                    }
                    if (!isExistLastDeviceType) {
                        return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCSTTD"));
                    }
                }
            }

            if (null == netRuleDiscover.getStartDate()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETJST"));
            }
            Date startTime = null;
            Date endTime = null;
            try {
                Long startDate = netRuleDiscover.getStartDate();
                if (startDate < 0) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJST"));
                }

                String startTimeStr = String.valueOf(netRuleDiscover.getStartDate());
                if (startTimeStr.length() != FIGURE_8) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJST"));
                }
                String ymd = startTimeStr.substring(startTimeStr.length() - 4);
                if (Integer.valueOf(ymd) > FIGURE_1231) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJST"));
                }
                startTime = DateUtil.formatTime(String.valueOf(netRuleDiscover.getStartDate()), "yyyyMMdd");

            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJST"));
            }

            if (startTime == null) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJST"));
            }

            if (null == netRuleDiscover.getEndDate()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETJET"));
            }

            try {
                Long endDate = netRuleDiscover.getEndDate();
                if (endDate < 0) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJET"));
                }
                String endTimeStr = String.valueOf(netRuleDiscover.getEndDate());
                if (endTimeStr.length() != FIGURE_8) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJET"));
                }
                String ymd = endTimeStr.substring(endTimeStr.length() - 4);
                if (Integer.valueOf(ymd) > FIGURE_1231) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJET"));
                }
                endTime = DateUtil.formatTime(String.valueOf(netRuleDiscover.getEndDate()), "yyyyMMdd");

            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJET"));
            }

            if (endTime == null) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCJET"));
            }

            if (netRuleDiscover.getStartDate() > netRuleDiscover.getEndDate()) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.TJSTCBGTTJET"));
            }

            if (StringUtils.isBlank(netRuleDiscover.getTimeSlot())) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETOTP"));
            }

            // 时间段
            String[] timeList = netRuleDiscover.getTimeSlot().split(",");
            if (timeList != null) {
                if (timeList.length > FIGURE_10) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.O0IAFTOTP"));
                }
                List<Integer[]> repeatValue = new LinkedList<>();
                try {
                    for (String time : timeList) {
                        String[] times = time.split("-");
                        if (times.length != 2) {
                            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCTP"));
                        }
                        Integer startTimeInt = Integer.valueOf(times[0]);
                        Integer endTimeInt = Integer.valueOf(times[1]);
                        if (startTimeInt < 0 || endTimeInt > 2359) {
                            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCTP"));
                        }
                        repeatValue.add(new Integer[]{startTimeInt, endTimeInt});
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
                            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCTP"));
                        }
                    }
                } catch (Exception e) {
                    return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCTP"));

                }
            }

            if (StringUtils.isBlank(netRuleDiscover.getRepeatWeek())) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCRP"));
            }

            String[] weeks = netRuleDiscover.getRepeatWeek().split(",");
            if (weeks.length > FIGURE_7) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCRP"));
            }
            try {
                int wk = -1;
                for (String week : weeks) {
                    wk = Integer.valueOf(week);
                    if (wk < 0 || wk > 7) {
                        return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCRP"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCRP"));
            }

        } else {
            if (StringUtils.isNotBlank(netRuleDiscover.getDeviceType())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNCATTDTDNNTPAV"));
            }
            if (StringUtils.isNotBlank(netRuleDiscover.getGroupId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNTICTGDNNTPAV"));
            }
            if (null != netRuleDiscover.getMaintainLevel()) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNTICTOAMLDNNTPAV"));
            }
            if (null != netRuleDiscover.getStartDate()) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNTICTSTDNNTBPAV"));
            }
            if (null != netRuleDiscover.getEndDate()) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNTICTSTDNNTBPAV"));
            }
            if (StringUtils.isNotBlank(netRuleDiscover.getTimeSlot())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WNTICNVIRFTTP"));
            }
            if (StringUtils.isNotBlank(netRuleDiscover.getRepeatWeek())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.WATINCNVIRFTRP"));
            }
        }

        String endIp = netRuleDiscover.getEndIp();
        String startIp = netRuleDiscover.getStartIp();

        if (IpVerify.verifyIPv6(endIp)) {

            endIp = IpVerify.getFullIPv6(endIp);
            startIp = IpVerify.getFullIPv6(startIp);
            String endIpLastSegment = endIp.substring(endIp.lastIndexOf(":") + 1);
            String startIpLastSegment = startIp.substring(startIp.lastIndexOf(":") + 1);
            // 判断结束ip的最后一位数是否小于开始ip的第四位数
            // 转成16 进制，在比较
            if (Integer.parseInt(endIpLastSegment, 16)
                    < Integer.parseInt(startIpLastSegment, 16)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TSSICBGTTESI"));
            }

        } else {
            // 判断结束ip的最后一位数是否小于开始ip的第四位数
            if (Integer.parseInt(netRuleDiscover.getEndIp().substring(netRuleDiscover.getEndIp().lastIndexOf(FULL_STOP) + 1))
                    < Integer.parseInt(netRuleDiscover.getStartIp().substring(netRuleDiscover.getStartIp().lastIndexOf(".") + 1))) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TSSICBGTTESI"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * ip格式校验
     *
     * @param ip
     * @return
     */
    public boolean checkIp(String ip) {
        return IPCheckUtil.isCorrectIp(ip);
    }

    @Override
    public PageList<NetRuleDiscoverResult> getPageList(NetRuleDiscoverQuery discover, Integer pageNo, Integer pageSize, Integer creatorId) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        handleIpPart(discover);
        PageList<NetRuleDiscoverResult> page = netRuleDiscoverDao.getPageList(discover, pageBounds, creatorId);
        return page;
    }

    /**
     * 处理ip段范围查询
     *
     * @param discover
     */
    private void handleIpPart(NetRuleDiscoverQuery discover) {
        discover.setKeywordStartIp(discover.getKeyword());
        discover.setKeywordEndIp(discover.getKeyword());
        if (null != discover.getKeyword() && discover.getKeyword().contains(SINGLE_BARRE)) {
            String[] ips = discover.getKeyword().split(" — ");
            if (FIGURE_2 == ips.length) {
                discover.setKeywordStartIp(ips[0]);
                discover.setKeywordEndIp(ips[1]);
            }
        }
    }

    @Override
    public Result<?> update(NetRuleDiscover netRuleDiscover) {
        Result<?> result = check(netRuleDiscover);
        if (result.getCode() == FIGURE_2) {
            return result;
        }
        // 查询该数据是否存在
        NetRuleDiscover res = netRuleDiscoverDao.queryDataById(netRuleDiscover.getId());
        if (null == res) {
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
        if(null != res.getIssuanceStatus() && (1 == res.getIssuanceStatus() || 4 == res.getIssuanceStatus())){
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.probeDetectingIPDataCannotModified"));
        }
        if (netRuleDiscover.getOrgId().intValue() != res.getOrgId().intValue()) {
            return new Result<>(MessageEnum.ID_NOT_BELONG_ENTERPRISE);
        }
        if (StringUtils.isNotBlank(netRuleDiscover.getLastDeviceType())) {
            String[] lastDeviceTypes = netRuleDiscover.getLastDeviceType().split(",");
            List<String> lastDeviceTypeList = Arrays.asList(lastDeviceTypes);
            netRuleDiscover.setLastDeviceType(lastDeviceTypeList.stream().distinct().collect(Collectors.joining(",")));
        }
        if (StringUtils.isNotBlank(netRuleDiscover.getDeviceType())) {
            String[] deviceTypes = netRuleDiscover.getDeviceType().split(",");
            List<String> deviceTypeList = Arrays.asList(deviceTypes);
            netRuleDiscover.setDeviceType(deviceTypeList.stream().distinct().collect(Collectors.joining(",")));
        }
        /*netRuleDiscover.setCreateTime(new Date());*/
        if (IpVerify.verifyIPv6(netRuleDiscover.getStartIp())) {
            netRuleDiscover.setShowStartIp(netRuleDiscover.getStartIp());
            netRuleDiscover.setStartIp(IpVerify.getShortIPv6(netRuleDiscover.getStartIp()));
        } else {
            netRuleDiscover.setShowStartIp(netRuleDiscover.getStartIp());
        }
        if (IpVerify.verifyIPv6(netRuleDiscover.getEndIp())) {
            netRuleDiscover.setShowEndIp(netRuleDiscover.getEndIp());
            netRuleDiscover.setEndIp(IpVerify.getShortIPv6(netRuleDiscover.getEndIp()));
        } else {
            netRuleDiscover.setShowEndIp(netRuleDiscover.getEndIp());
        }
        netRuleDiscoverDao.update(netRuleDiscover);
        LogContent data = new LogContent();
        data.setId(netRuleDiscover.getId() != null ? String.valueOf(netRuleDiscover.getId()) : "");
        data.setName(netRuleDiscover.getName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result<?> updateStatus(String ids, Integer status, Integer creatorId) {
        List<Integer> listIds = new ArrayList<>();
        // 查询该数据是否存在
        List<String> list = Arrays.asList(ids.split(","));
        for (String id : list) {
            listIds.add(Integer.valueOf(id));
            int res = netRuleDiscoverDao.queryCountById(Integer.valueOf(id));
            if (res == 0) {
                return new Result<>(MessageEnum.NOT_DATA_REFRESH);
            }
        }
        /*netRuleDiscoverDao.updateStatus(listIds, status, new Date(), creatorId);*/
        if(1 == status){//禁用
            List<NetRuleDiscover> netRuleDiscovers = netRuleDiscoverDao.findNetRuleDiscoverByIds(listIds);
            List<Integer> finishRuleDiscoverIds = new ArrayList<>();
            List<Integer> noFinishRuleDiscoverIds = new ArrayList<>();
            if(!CollectionUtils.isEmpty(netRuleDiscovers)){
                for (NetRuleDiscover netRuleDiscover:netRuleDiscovers) {
                    if(null != netRuleDiscover.getIssuanceStatus() && 2 == netRuleDiscover.getIssuanceStatus()){
                        finishRuleDiscoverIds.add(netRuleDiscover.getId());
                    }else{
                        noFinishRuleDiscoverIds.add(netRuleDiscover.getId());
                    }
                }
            }
            if(!CollectionUtils.isEmpty(finishRuleDiscoverIds)){
                netRuleDiscoverDao.updateStatus(finishRuleDiscoverIds, status, null, creatorId,0,null,null,"100","100");
            }
            if(!CollectionUtils.isEmpty(noFinishRuleDiscoverIds)){
                netRuleDiscoverDao.updateStatus(noFinishRuleDiscoverIds, status, null, creatorId,0,null,null,null,null);
            }
        }else{//启用
            //处理暂停后启动如果是发现中或识别中时，保存之前的状态，页面上需要展示
            List<NetRuleDiscover> netRuleDiscovers = netRuleDiscoverDao.findNetRuleDiscoverByIds(listIds);
            if(!CollectionUtils.isEmpty(netRuleDiscovers)){
                List<Integer> newIds = new ArrayList<>();
                for (NetRuleDiscover netRuleDiscover:netRuleDiscovers) {
                    if(null != netRuleDiscover.getIssuanceStatus()){
                        if(1 == netRuleDiscover.getIssuanceStatus() || 4 == netRuleDiscover.getIssuanceStatus()){
                            netRuleDiscoverDao.updateStatusById(netRuleDiscover.getId(), status, null, creatorId,1,2,netRuleDiscover.getIssuanceStatus());
                        }else{
                            newIds.add(netRuleDiscover.getId());
                        }
                    }else{
                        newIds.add(netRuleDiscover.getId());
                    }
                }
                if(!CollectionUtils.isEmpty(newIds)){
                    netRuleDiscoverDao.updateStatus(newIds, status, null, creatorId,1,2,null,null,null);
                }
            }
        }
        if(!CollectionUtils.isEmpty(listIds) && 0 == status){
            List<NetRuleDiscover> netRuleDiscovers = netRuleDiscoverDao.findNetRuleDiscoverByIds(listIds);
            if(!CollectionUtils.isEmpty(netRuleDiscovers)){
                for (NetRuleDiscover netRuleDiscover:netRuleDiscovers) {
                    Date currDate = new Date();
                    try {
                        String startTime = DateUtil.getAddOfSubDateHMS(DateUtil.getTimeStr(currDate), 4, -netRuleDiscover.getIntervalTime());
                        netRuleDiscoverDao.updateNetRuleExcuteByRuleId(netRuleDiscover.getId(),DateUtil.parseDate(startTime));
                    }catch (Exception e){

                    }
                }
            }
        }
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("net_rule_discover", "name", "id", ids));
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public NetRuleDiscover queryDataById(Integer id) {
        return netRuleDiscoverDao.queryDataById(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<?> delete(String ids, User user) {
        String[] arr = ids.split(",");
        List<Integer> listIds = new ArrayList<>();
        List<Integer> orgids = getUserOrgIds(user);
        List<NetRuleDiscover> netRuleDiscovers = new ArrayList<>();
        for (String id : arr) {
            listIds.add(Integer.valueOf(id));
            NetRuleDiscover bean = netRuleDiscoverDao.queryDataById(Integer.parseInt(id));
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            netRuleDiscovers.add(bean);
        }
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("net_rule_discover", "name", "id", ids));
        netRuleDiscoverDao.deleteById(listIds);
        netRuleDiscoverDao.deleteDataByRuleId(listIds);
        netRuleDiscoverDao.deleteExcuteByRuleId(listIds);
        netRuleDiscoverDao.deleteNetDataDiscoverReportDataByRuleIds(listIds);
        if(!CollectionUtils.isEmpty(netRuleDiscovers)){
            Date currentDate = new Date();
            for (NetRuleDiscover netRuleDiscover:netRuleDiscovers) {
                NetRuleDiscoverDelete netRuleDiscoverDelete = new NetRuleDiscoverDelete();
                netRuleDiscoverDelete.setRuleId(netRuleDiscover.getId());
                netRuleDiscoverDelete.setGetherCode(netRuleDiscover.getGetherCode());
                netRuleDiscoverDelete.setCreateTime(currentDate);
                netRuleDiscoverDao.insertNetRuleDiscoverDelete(netRuleDiscoverDelete);
            }
        }
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 获取用户的组织ids
     *
     * @param user
     * @return
     */
    private List<Integer> getUserOrgIds(User user) {
        List<Integer> orgids = new ArrayList<>();
        if (null != user) {
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgids.addAll(user.getOrg().getChildrenIds());
                }
            }
        }
        return orgids;
    }

    public Result<?> check(NetRuleDiscover netRuleDiscover) {
        //检查采集器是否属于该企业
        List<SysGether> sysGethers = netRuleDiscoverDao.findSysGetherByOrgIdAndGetherCode(netRuleDiscover.getGetherCode(), null);
        if (sysGethers.isEmpty()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCC"));
        }
        // 根据采集器编码查询ip段
        List<NetRuleDiscover> listIpRange = netRuleDiscoverDao.queryIpByCode(netRuleDiscover.getGetherCode(), netRuleDiscover.getOrgId());
        for (NetRuleDiscover netRuleDiscover1 : listIpRange) {
            if (!netRuleDiscover1.getId().equals(netRuleDiscover.getId())) {
                if (ipRange1IntersectIpRange2(netRuleDiscover.getStartIp(), netRuleDiscover.getEndIp(), netRuleDiscover1.getStartIp(), netRuleDiscover1.getEndIp())) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TSIRAE"));
                }
            }
        }
        // 根据采集器编码查询规则名称
        List<NetRuleDiscover> listName = netRuleDiscoverDao.queryNameByOrgId(netRuleDiscover.getOrgId());
        for (NetRuleDiscover netRuleDiscover1 : listName) {
            if (!netRuleDiscover1.getId().equals(netRuleDiscover.getId())) {
                if (netRuleDiscover1.getName().equals(netRuleDiscover.getName())) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TSRNAE"));
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 判断两个ip段是否相交
     *
     * @return 是否相交
     */
    public static boolean ipRange1IntersectIpRange2(String beginIp1, String endIp1, String beginIp2, String endIp2) {
            return getIpv4Long(endIp1) >= getIpv4Long(beginIp2) && getIpv4Long(endIp2) >= getIpv4Long(beginIp1);
    }

    /**
     * 将IP转换为Long类型
     *
     * @param ip 待转换的IP
     * @return 转换为Long后的值
     */
    public static long getIpv4Long(String ip) {
        // 去除空格
        ip = ip.trim();
        boolean ipv6State = false;
        String separation = "\\.";
        if (IpVerify.verifyIPv6(ip)) {
            ip = IpVerify.getFullIPv6(ip);
            ipv6State = true;
            separation = ":";
        }
        long ip2Long = 0L;

        String[] ipSplits = ip.split(separation);
        for (String ipSplit : ipSplits) {
            ip2Long = ip2Long << 8 | (ipv6State ? Integer.parseInt(ipSplit, 16) : Integer.parseInt(ipSplit));
        }
        return ip2Long;
    }
}
