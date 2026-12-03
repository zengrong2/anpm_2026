package com.wdkj.plugs.pathhealthy.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.RouteQuery;
import com.wdkj.plugs.model.vo.VRouteInfo;
import com.wdkj.plugs.model.vo.VRouteTrendVo;
import com.wdkj.plugs.pathhealthy.service.IPathHealthyService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.sort.PathSortFieldEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;




import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * Description:
 * Created by zoujian ON 2021/1/21.
 */
@RestController
@RequestMapping("/pathhealthy")

public class PathHealthyController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static final Logger logger = LoggerFactory.getLogger(PathHealthyController.class);

    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    private IPathHealthyService routeService;



    @PostMapping("/getRouteHealthList")
//    
    
    
    public Result<?> getRouteHealthList(HttpServletRequest request, RouteQuery routeQuery) {
        try {

            if (Objects.isNull(routeQuery.getPageNo())) {
                routeQuery.setPageNo(1);
            }

            if (Objects.isNull(routeQuery.getPageSize())) {
                routeQuery.setPageSize(10);
            }


            if (StringUtils.isEmpty(routeQuery.getStartTime()) || StringUtils.isEmpty(routeQuery.getEndTime())) {
                return new Result<>(MessageEnum.SUCCESS_QUERY,
                        new PageList(Collections.EMPTY_LIST, new Paginator(routeQuery.getPageNo(), routeQuery.getPageSize(), 0)));
            }

            if(org.apache.commons.lang3.StringUtils.isNotBlank(routeQuery.getSearchKeys())){
                String error = CheckParamsUtils.checkStringSql(routeQuery.getSearchKeys() , localeMessage.getMessage("nodeQuality.Keywords"));
                if (!StringUtils.isEmpty(error)) {
                    return new Result<>(MessageEnum.SUCCESS_QUERY,
                            new PageList(Collections.EMPTY_LIST, new Paginator(routeQuery.getPageNo(), routeQuery.getPageSize(), 0)));
                }
            }

            if (CollectionUtils.isEmpty(routeQuery.getTaskList())) {
                String taskIds = routeQuery.getTaskIds();
                if (StringUtils.isNotEmpty(taskIds)) {
                    List<Integer> taskIdList = Arrays.asList(taskIds.split(",")).stream().
                            map(item -> Integer.parseInt(item)).collect(Collectors.toList());
                    routeQuery.setTaskList(taskIdList);
                }
            }
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            SimpleDateFormat sdfDay = new SimpleDateFormat("yyyyMMdd");
            Date tempDate = sdf.parse(routeQuery.getStartTime());
            routeQuery.setStartDay(Long.valueOf(sdfDay.format(tempDate)));
            tempDate = sdf.parse(routeQuery.getEndTime());
            routeQuery.setEndDay(Long.valueOf(sdfDay.format(tempDate)));
            User user = Context.getCurrentUser(request);
            if (user == null) {
                HttpSession session = request.getSession();
                String tokenId = request.getHeader("tokenId");
                user = (User) session.getAttribute(tokenId);
                if (user == null) {
                    return new Result<>(MessageEnum.LOGIN_NO, localeMessage.getMessage("nodeQuality.pleaseLoginAgain"));
                }
            }
            if (routeQuery.getOrgId() != null) {
                routeQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(routeQuery.getOrgId(), user));
            }
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    routeQuery.setOrgList(user.getOrg().getChildrenIds());
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    routeQuery.setCreatorId(user.getId());
                }
            }
            if (!SortFieldVerifyUtils.contrast(PathSortFieldEnum.getList(), routeQuery.getFieldName(), routeQuery.getOrderBy())) {
                routeQuery.setFieldName(null);
                routeQuery.setOrderBy(null);
            }
            Map<String, Object> pageList = routeService.getRouteListTemp(routeQuery);
            return new Result<>(MessageEnum.SUCCESS_QUERY, pageList);

        } catch (Exception e) {
            logger.error("查询拨测健康档案列表信息出错，错误原因：error=>", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getLinkHealthList")
    
    
    public Result<?> getLinkHealthList(HttpServletRequest request, RouteQuery routeQuery) {
        try {

            if (Objects.isNull(routeQuery.getPageNo())) {
                routeQuery.setPageNo(1);
            }

            if (Objects.isNull(routeQuery.getPageSize())) {
                routeQuery.setPageSize(10);
            }

            if (StringUtils.isEmpty(routeQuery.getStartTime()) || StringUtils.isEmpty(routeQuery.getEndTime())) {
                return new Result<>(MessageEnum.SUCCESS_QUERY,
                        new PageList(Collections.EMPTY_LIST, new Paginator(routeQuery.getPageNo(), routeQuery.getPageSize(), 0)));
            }

            if(org.apache.commons.lang3.StringUtils.isNotBlank(routeQuery.getSearchKeys())){
                String error = CheckParamsUtils.checkStringSql(routeQuery.getSearchKeys() , localeMessage.getMessage("nodeQuality.Keywords"));
                if (!StringUtils.isEmpty(error)) {
                    return new Result<>(MessageEnum.SUCCESS_QUERY,
                            new PageList(Collections.EMPTY_LIST, new Paginator(routeQuery.getPageNo(), routeQuery.getPageSize(), 0)));
                }
            }

            if (CollectionUtils.isEmpty(routeQuery.getTaskList())) {
                String taskIds = routeQuery.getTaskIds();
                if (StringUtils.isNotEmpty(taskIds)) {
                    List<Integer> taskIdList = Arrays.asList(taskIds.split(",")).stream().
                            map(item -> Integer.parseInt(item)).collect(Collectors.toList());
                    routeQuery.setTaskList(taskIdList);
                }
            }

            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            SimpleDateFormat sdfDay = new SimpleDateFormat("yyyyMMdd");
            Date tempDate = sdf.parse(routeQuery.getStartTime());
            routeQuery.setStartDay(Long.valueOf(sdfDay.format(tempDate)));
            tempDate = sdf.parse(routeQuery.getEndTime());
            routeQuery.setEndDay(Long.valueOf(sdfDay.format(tempDate)));
            User user = Context.getCurrentUser(request);
            if (user == null) {
                HttpSession session = request.getSession();
                String tokenId = request.getHeader("tokenId");
                user = (User) session.getAttribute(tokenId);
                if (user == null) return new Result<>(MessageEnum.LOGIN_NO, MessageEnum.LOGIN_AGAIN.lable());
            }

            if (routeQuery.getOrgId() != null) {
                routeQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(routeQuery.getOrgId(), user));
            }
            if (routeQuery.getOrgId() == null) {
                if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                } else {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        routeQuery.setOrgList(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        routeQuery.setCreatorId(user.getId());
                    }
                }
            }
            Map<String, Object> pageList = routeService.getLinkRouteList(routeQuery);
            return new Result<>(MessageEnum.SUCCESS_QUERY, pageList);

        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询拨测健康档案列表获取路径信息出错，错误原因：", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/getDelayLossTrend")
    
    public Result<?> getDelayLossTrend(RouteQuery routeQuery) {
        try {
            VRouteTrendVo routeTrendVo = routeService.getDelayLossTrend(routeQuery);
            return new Result<>(MessageEnum.SUCCESS, routeTrendVo);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("getDelayLossTrend Error={}", e.getMessage());
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @SuppressWarnings("unchecked")
    @GetMapping("/exportRouteHealthList")
//    
    
    
    public void exportRouteHealthList(HttpServletResponse response, HttpServletRequest request, RouteQuery routeQuery, String ids) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("pathHealthy.DTHFD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");//file_name = URLEncoder.encode(file_name,"UTF-8");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //write excel file
            //1、title
            List<String> titles = new ArrayList<>();
//            titles.add("序号");
            titles.add(localeMessage.getMessage("pathHealthy.TaskNumber"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.TargetIP"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.targetName"));
            titles.add(localeMessage.getMessage("analysis.availability"));
            titles.add(localeMessage.getMessage("analysis.ExcellentRate"));
            titles.add(localeMessage.getMessage("pathHealthy.MaximumDelay"));
            titles.add(localeMessage.getMessage("pathHealthy.DelayAverage"));
            titles.add(localeMessage.getMessage("pathHealthy.MaximumPacket"));
            titles.add(localeMessage.getMessage("pathHealthy.PacketLossAverage"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.ATOD"));
            titles.add(localeMessage.getMessage("analysis.CID"));

            //2、data
            List<VRouteInfo> infoList = new ArrayList<>();
            Result<?> result = getRouteHealthList(request, routeQuery);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return;
            }
            PageList<VRouteInfo> page = (PageList<VRouteInfo>) result.getData();
            if (StringUtils.isEmpty(ids)) {
                infoList = page;
            } else {
                List<VRouteInfo> tempInfoList = page;
                String[] idArray = ids.split(",");
                List<String> idList = Arrays.asList(idArray);
                for (VRouteInfo routeInfo : tempInfoList) {
                    String id = routeInfo.getLinkId() + "";
                    if (idList.contains(id)) {
                        infoList.add(routeInfo);
                    }
                }
            }

            List<List<Object>> dataList = new ArrayList<>();
            for (int i = 0; i < infoList.size(); i++) {
                List<Object> tempList = new ArrayList<>();
                VRouteInfo routeInfo = infoList.get(i);
//                tempList.add(i+1);
                tempList.add(routeInfo.getDisplayId());
                tempList.add(routeInfo.getOrgName());
                tempList.add(routeInfo.getSourceIp());
                tempList.add(routeInfo.getDestIp());
                tempList.add(routeInfo.getDestName());
                tempList.add(routeInfo.getUseRate() + "%");
                tempList.add(routeInfo.getGoodRate() + "%");
                tempList.add(routeInfo.getMaxDelay() + "ms");
                tempList.add(routeInfo.getAvgDelay() + "ms");
                tempList.add(routeInfo.getMaxLossRate() + "%");
                tempList.add(routeInfo.getAvgLossRate() + "%");
                tempList.add(formatDuration(routeInfo.getDegradationDuration()));
                tempList.add(formatDuration(routeInfo.getBrokenDuration()));
                dataList.add(tempList);
            }
            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("pathHealthy.DHRD"));
            ExcelUtils.writeDataToWorkbook(titles, dataList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();

        } catch (Exception ee) {
            ee.printStackTrace();
        } finally {
            try {
                //关闭文件流
                if (os != null) {
                    os.flush();
                    os.close();
                }
            } catch (Exception ee) {
            }
        }
    }


    //格式化时长为天小时分钟格式
    private String formatDuration(Long duration) {
        StringBuffer durationStr = new StringBuffer();
        if (duration / (FIGURE_60 * FIGURE_60 * FIGURE_24) >= 1) {
            long day = duration / (60 * 60 * 24);
            duration = duration - day * (60 * 60 * 24);
            durationStr.append(day);
            durationStr.append(localeMessage.getMessage("alarmDegradationPath.sky"));
        }
        if (duration / (FIGURE_60 * FIGURE_60) >= 1) {
            long hour = duration / (60 * 60);
            duration = duration - hour * (60 * 60);
            durationStr.append(hour);
            durationStr.append(localeMessage.getMessage("alarmDegradationPath.Hour"));
        }
        if (duration / FIGURE_60 >= 1) {
            long minute = duration / 60;
            duration = duration - minute * 60;
            durationStr.append(minute);
            durationStr.append(localeMessage.getMessage("alarmDegradationPath.point"));
        }
        if (duration > 0) {
            durationStr.append(duration);
            durationStr.append(localeMessage.getMessage("alarmDegradationPath.Second"));
        }
        return durationStr.toString();
    }

    /**
     * 拨测健康档案导出没有调用后端接口，无法记录安全审计日志，此接口用于记录安全审计日志
     *
     * @param request
     * @return
     */
    
    @PostMapping("/exportData")
    public Result<?> exportData(HttpServletRequest request) {
        return new Result<>(MessageEnum.SUCCESS);
    }
}
