package com.wdkj.plugs.netdiscover.web;

import com.google.common.util.concurrent.RateLimiter;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.NetDataDiscoverQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.NetDataDiscover;
import com.wdkj.plugs.model.po.NetDataDiscoverChangesRecord;
import com.wdkj.plugs.model.to.NetDataDiscoverResult;
import com.wdkj.plugs.netdiscover.service.INetDataDiscoverService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.sysparam.SystemParam;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_10;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_1231;

/**
 * @author xiewenjie
 * @date 2022/4/26
 */
@RestController
@RequestMapping("/netDiscoverData")

public class NetDataDiscoverController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(NetDataDiscoverController.class);
    @Autowired
    private INetDataDiscoverService netDataDiscoverService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @Resource
    private IDataTableQueryService dataTableQueryService;


    /**
     * 列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/list")
//    
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, NetDataDiscoverQuery netDataDiscoverQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            pageNo = pageNo == null ? 1 : pageNo;
            pageSize = pageSize == null ? 10 : pageSize;
            Integer creatorId = null;
            if (null != netDataDiscoverQuery.getOrgId()) {
                netDataDiscoverQuery.setOrgIdList(orgQueryService.findChildrenOrgAndDepartById(netDataDiscoverQuery.getOrgId(), user));
            }else {
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        netDataDiscoverQuery.setOrgIdList(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        creatorId = user.getId();
                    }
                }
            }
            /*Integer roleRange = user.getRoleRange();
            Integer creatorId = null;
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    netDataDiscoverQuery.setOrgIdList(user.getOrg().getChildrenIds());
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }*/
            String error = CheckParamsUtils.checkStringSql(netDataDiscoverQuery.getKeyword(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            }
            error = CheckParamsUtils.checkStringSql(netDataDiscoverQuery.getDeviceType(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            }
            error = CheckParamsUtils.checkStringSql(netDataDiscoverQuery.getEndDate(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            } else {
                if(StringUtils.isNotBlank(netDataDiscoverQuery.getEndDate())){
                    try {
                        DateUtil.formatTime(netDataDiscoverQuery.getEndDate(), DateUtil.YYYYMMDDHHMMSS);
                    } catch (Exception e) {
                        return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
                    }
                }
            }
            error = CheckParamsUtils.checkStringSql(netDataDiscoverQuery.getStartDate(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            } else {
                if(StringUtils.isNotBlank(netDataDiscoverQuery.getStartDate())){
                    try {
                        DateUtil.formatTime(netDataDiscoverQuery.getStartDate(), DateUtil.YYYYMMDDHHMMSS);
                    } catch (Exception e) {
                        return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
                    }
                }
            }
            error = CheckParamsUtils.checkStringSql(netDataDiscoverQuery.getTaskCode(), null);
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            }


            PageList<NetDataDiscoverResult> list = netDataDiscoverService.getPageList(netDataDiscoverQuery, pageNo, pageSize, creatorId);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query netRuleDiscoverQuery List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDetail")
//    
    
    public Result<?> getDetail(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (id == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            Map<String, String> netDataDiscover = netDataDiscoverService.queryDataById(id);
            if (null == netDataDiscover) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NOT_DATA_REFRESH.lable());
            }

            return new Result<>(MessageEnum.SUCCESS, netDataDiscover);
        } catch (Exception e) {
            logger.error("update delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
    }


    @PostMapping("/update")
//    
    
    public Result<?> update(NetDataDiscover netDataDiscover, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String error = validateUpdateParam(netDataDiscover);
            if (StringUtils.isNotBlank(error)) {
                return new Result(MessageEnum.FAIL, error);
            }
            netDataDiscover.setCreatorId(user.getId());
            //数据有效性校验
            Result<?> result = netDataDiscoverService.updateValidationFlag(netDataDiscover, false, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netDataDiscoverService.update(netDataDiscover, user);
        } catch (Exception e) {
            logger.error("update updateStatus  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/createTask")
//    
    
    public Result<?> createTask(NetDataDiscover netDataDiscover, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String error = validateParam(netDataDiscover,false);
            if (StringUtils.isNotBlank(error)) {
                return new Result(MessageEnum.FAIL, error);
            }
            netDataDiscover.setCreatorId(user.getId());
            //数据有效性校验
            Result<?> result = netDataDiscoverService.createTaskValidationFlag(netDataDiscover, false, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netDataDiscoverService.createTask(netDataDiscover, user);
        } catch (Exception e) {
            logger.error("update updateStatus  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /***
     *
     id: 6851
     deviceType: 4
     */
    private String validateUpdateParam(NetDataDiscover netDataDiscover) {

        String error = CheckParamsUtils.nullFilter(netDataDiscover.getId(), "id");
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        NetDataDiscover netDataDis = netDataDiscoverService.findById(Integer.valueOf(netDataDiscover.getId()));
        if (Objects.isNull(netDataDis)) {
            return localeMessage.getMessage("backup.PETCI");
        }

        error = CheckParamsUtils.nullFilter(netDataDiscover.getDeviceType(), localeMessage.getMessage("deviceDiscover.EquipmentType"));
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("deviceDiscover.PETCDT");
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netDataDiscover.getDeviceType(), localeMessage.getMessage("deviceDiscover.EquipmentType"));
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("deviceDiscover.PETCDT");
        }
        try {
            List<String> idList = ListUtils.StringToListStr(netDataDiscover.getDeviceType());
            if (!CollectionUtils.isEmpty(idList) && idList.size() > 1) {
                throw new ServiceException("");
            }
            String deviceType = netDataDiscover.getDeviceType();
//            List<DataTable> codeTableList = dataTableQueryService.findDataListByKey(SystemParam.NET_DEVICE_TYPE);
            List<DataTable> codeTableList = dataTableQueryService.findDeviceTypeList();
            if (!CollectionUtils.isEmpty(codeTableList)) {
                DataTable deviceTypeParam = codeTableList.stream().filter(dataTable -> {
                    return dataTable.getValue().equals(deviceType);
                }).findFirst().orElse(null);


                if (Objects.isNull(deviceTypeParam)) {
                    // 就说明是 新增加
                    netDataDiscover.setDeviceTypeStr(deviceType);
                    netDataDiscover.setDeviceType(null);
                }else{
                    netDataDiscover.setDeviceTypeStr(null);
                }
            }
        } catch (Exception e) {
            return localeMessage.getMessage("deviceDiscover.PETCDT");
        }


        return "";
    }

    /***
     *
     * id: 1015
     * groupId: 1
     * maintainLevel: 2
     * startDate: 20230214
     * endDate: 20990101
     * repeatWeek: 1,2,3,4,5,6,7
     * timeSlot: 0000-0159,0200-2359
     */
    private String validateParam(NetDataDiscover netDataDiscover,Boolean isBatchCreateTask) {


        /*String error = CheckParamsUtils.nullFilter(netDataDiscover.getId(), "id");
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("backup.PETCI");
        }*/
        String error = "";
        if(isBatchCreateTask){
            if (CollectionUtils.isEmpty(netDataDiscover.getIds())) {
                return localeMessage.getMessage("phytopo.correctId");
            }
        }else{
            error = CheckParamsUtils.nullFilter(netDataDiscover.getId(), "id");
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("phytopo.correctId");
            }
        }

//
//        NetDataDiscover netDataDis = netDataDiscoverService.findById(netDataDiscover.getId());
//        if (Objects.isNull(netDataDis)) {
//            return "请输入正确的id";
//        }

        error = CheckParamsUtils.nullFilter(netDataDiscover.getMaintainLevel(), localeMessage.getMessage("deviceDiscover.OAML"));
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("netDiscover.PETCOAML");
        }

        try {
            String maintainLevel = String.valueOf(netDataDiscover.getMaintainLevel());
            List<DataTable> codeTableList = dataTableQueryService.findDataListByKey(SystemParam.MAINTAIN_LEVEL);
            if (!CollectionUtils.isEmpty(codeTableList)) {
                DataTable deviceTypeParam = codeTableList.stream().filter(dataTable -> {
                    return dataTable.getValue().equals(maintainLevel);
                }).findFirst().orElse(null);

                if (Objects.isNull(deviceTypeParam)) {
                    throw new ServiceException("");
                }
            }
        } catch (Exception e) {
            return localeMessage.getMessage("netDiscover.PETCOAML");
        }


        Date startTime = null, endTime = null;
        if (Objects.nonNull(netDataDiscover.getStartDate())) {
            error = CheckParamsUtils.nullFilter(netDataDiscover.getStartDate(), localeMessage.getMessage("netDiscover.JobStartTime"));
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("netDiscover.PETCJST");
            }
            try {
                startTime = DateUtil.formatTime(String.valueOf(netDataDiscover.getStartDate()), "yyyyMMdd");
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCJST");
            }
            if (Objects.isNull(startTime)) {
                return localeMessage.getMessage("netDiscover.PETCJST");
            }
            String startT = String.valueOf(netDataDiscover.getStartDate());
            startT = startT.substring(startT.length() - 4);
            if (Integer.valueOf(startT) > FIGURE_1231) {
                return localeMessage.getMessage("netDiscover.PETCJST");
            }
        }

        if (Objects.nonNull(netDataDiscover.getEndDate())) {
            error = CheckParamsUtils.nullFilter(netDataDiscover.getEndDate(), localeMessage.getMessage("netDiscover.JobEndTime"));
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("netDiscover.PETCJET");
            }
            try {
                endTime = DateUtil.formatTime(String.valueOf(netDataDiscover.getEndDate()), "yyyyMMdd");
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCJET");
            }

            if (Objects.isNull(endTime)) {
                return localeMessage.getMessage("netDiscover.PETCJET");
            }

            String endT = String.valueOf(netDataDiscover.getEndDate());
            endT = endT.substring(endT.length() - 4);
            if (Integer.valueOf(endT) > FIGURE_1231) {
                return localeMessage.getMessage("netDiscover.PETCJET");
            }

        }

        if (Objects.nonNull(startTime) && Objects.nonNull(endTime)) {
            if (startTime.compareTo(endTime) > 0) {
                return localeMessage.getMessage("netDiscover.TJSTCBGTTJET");
            }
        }


        error = CheckParamsUtils.nullFilter(netDataDiscover.getRepeatWeek(), localeMessage.getMessage("netDiscover.RepeatCycle"));
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("netDiscover.PETCRP");
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netDataDiscover.getRepeatWeek(), localeMessage.getMessage("netDiscover.RepeatCycle"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        try {
            List<Integer> idList = ListUtils.StringToList(netDataDiscover.getRepeatWeek());
            if (!CollectionUtils.isEmpty(idList)) {
                Integer data = idList.stream().filter(repeatWeek -> {
                    return repeatWeek < 0 || repeatWeek > 7;
                }).findFirst().orElse(null);
                if (Objects.nonNull(data)) {
                    return localeMessage.getMessage("netDiscover.PETCRP");
                }
            }
        } catch (Exception e) {
            return localeMessage.getMessage("netDiscover.PETCRP");
        }


        error = CheckParamsUtils.nullFilter(netDataDiscover.getTimeSlot(), localeMessage.getMessage("netDiscover.WorkingTimePeriod"));
        if (StringUtils.isNotBlank(error)) {
            return localeMessage.getMessage("netDiscover.PETCOTP");
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(netDataDiscover.getTimeSlot(), localeMessage.getMessage("netDiscover.WorkingTimePeriod"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        try {
            String[] times = netDataDiscover.getTimeSlot().split(",");
            if (times.length > FIGURE_10) {
                return localeMessage.getMessage("netDiscover.O0IAFTTP");
            }

            List<Integer[]> repeatValue = new LinkedList<>();
            for (String time : times) {
                if (StringUtils.isBlank(time)) {
                    return localeMessage.getMessage("netDiscover.PETCOTP");
                }
                String[] dateTimes = time.split("-");
                if (dateTimes.length != 2) {
                    return localeMessage.getMessage("netDiscover.PETCOTP");
                }

                if (StringUtils.isBlank(dateTimes[0]) || StringUtils.isBlank(dateTimes[1])) {
                    return localeMessage.getMessage("netDiscover.PETCOTP");
                }

                int startTimeLong = Integer.valueOf(dateTimes[0]);
                int endTimeLong = Integer.valueOf(dateTimes[1]);
                if (startTimeLong < 0 || endTimeLong > 2359) {
                    return localeMessage.getMessage("netDiscover.PETCOTP");
                }
                repeatValue.add(new Integer[]{startTimeLong, endTimeLong});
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
                    return localeMessage.getMessage("netDiscover.PETCOTP");
                }
            }

        } catch (Exception e) {
            return localeMessage.getMessage("netDiscover.PETCOTP");
        }

        if (StringUtils.isNotBlank(netDataDiscover.getGroupId())) {
            error = CheckParamsUtils.intFilter(netDataDiscover.getGroupId(), localeMessage.getMessage("analysis.Group"));
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("deviceDiscover.PETCG");
            }
            Group group = netDataDiscoverService.findGroupData(Integer.valueOf(netDataDiscover.getGroupId()));
            if (Objects.isNull(group)) {
                return localeMessage.getMessage("deviceDiscover.PETCG");
            }
        }
        return "";
    }

    @PostMapping("/delete")
//    
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {

            String error = CheckParamsUtils.nullFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            List<Integer> idList = null;
            try {
                idList = ListUtils.StringToList(ids);
                if (!CollectionUtils.isEmpty(idList)) {
                    Integer data = idList.stream().filter(id -> id < 0).findFirst().orElse(null);
                    if (Objects.nonNull(data)) {
                        throw new ServiceException("");
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }

            //数据有效性校验
            Result<?> result = netDataDiscoverService.validationFlag(idList);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netDataDiscoverService.delete(ids);
        } catch (Exception e) {
            logger.error("update delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/queryRuleDiscover")
    
    public Result<?> queryRuleDiscover(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<NetDataDiscoverResult> ruleList = netDataDiscoverService.queryRuleDiscover(user);
            return new Result<>(MessageEnum.SUCCESS, ruleList);
        } catch (Exception e) {
            logger.error("update delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }



    /**
     * 自动发现变化记录
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/discoverChangesRecordList")
    
    
    public Result<?> discoverChangesRecordList(Integer pageNo, Integer pageSize,  Integer netDataDiscoverId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<NetDataDiscoverChangesRecord> list = netDataDiscoverService.discoverChangesRecordList(user, netDataDiscoverId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupDialList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/batchCreateTask")
//    
    
    public Result<?> batchCreateTask(NetDataDiscover netDataDiscover, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String error = validateParam(netDataDiscover,true);
            if (StringUtils.isNotBlank(error)) {
                return new Result(MessageEnum.FAIL, error);
            }
            netDataDiscover.setCreatorId(user.getId());
            //数据有效性校验
            Result<?> result = netDataDiscoverService.batchCreateTaskValidationFlag(netDataDiscover, false, user);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return netDataDiscoverService.batchCreateTask(netDataDiscover, user);
        } catch (Exception e) {
            logger.error("update updateStatus  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @GetMapping("/excelExport")
    
    public void excelExport(HttpServletRequest request, HttpServletResponse response, NetDataDiscoverQuery netDataDiscoverQuery) {
        User user = Context.getCurrentUser(request);
        if (user != null) {
            Integer creatorId = null;
            if (null != netDataDiscoverQuery.getOrgId()) {
                netDataDiscoverQuery.setOrgIdList(orgQueryService.findChildrenOrgAndDepartById(netDataDiscoverQuery.getOrgId(), user));
            }else {
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        netDataDiscoverQuery.setOrgIdList(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        creatorId = user.getId();
                    }
                }
            }
            netDataDiscoverService.excelExport(netDataDiscoverQuery,response,request,creatorId);
        }
    }

}
