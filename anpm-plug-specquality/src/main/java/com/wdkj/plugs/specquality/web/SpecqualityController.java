package com.wdkj.plugs.specquality.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SpecqualityEventListQuery;
import com.wdkj.plugs.model.bo.SpecqualityListQuery;
import com.wdkj.plugs.model.bo.SpecqualityQuery;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.specquality.service.ISpecqualityService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;


import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_62;

/**
 * 专线质差分析控制器
 *
 * @author WuJuncheng
 * @date 2021/08/03
 */
@RestController
@RequestMapping("/specquality")

public class SpecqualityController extends MController {
    private static final Logger logger = LoggerFactory.getLogger(SpecqualityController.class);

    @Resource
    private ISpecqualityService specqualityService;

    @Autowired
    private HttpServletRequest request;

    @PostMapping(value = "/getSpecNumStatistic")
    
    public Result<VSpecqualityNumStatistic> getSpecNumStatistic(@RequestBody SpecqualityQuery specqualityQuery) {
        try {
            if (StringUtils.isNotBlank(specqualityQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specqualityQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specqualityQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specqualityQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VSpecqualityNumStatistic specNumStatistic = specqualityService.getSpecNumStatistic(user, specqualityQuery);
            return new Result<>(MessageEnum.SUCCESS, specNumStatistic);
        } catch (Exception e) {
            logger.error("专线质差分析-专线数量统计出错-> {}", e.getMessage(), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping(value = "/getBrokenSpecTop")
    
    public Result<List<VSpecqualityAnalysisTop>> getBrokenSpecTop(@RequestBody SpecqualityQuery specqualityQuery) {
        try {
            if (StringUtils.isNotBlank(specqualityQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specqualityQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specqualityQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specqualityQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<VSpecqualityAnalysisTop> brokenSpecTopList = specqualityService.getBrokenSpecTop(user, specqualityQuery);
            return new Result<>(MessageEnum.SUCCESS, brokenSpecTopList);
        } catch (Exception e) {
            logger.error("专线质差分析-中断TOP出错 error -> ", e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping(value = "/getDegradationSpecTop")
    
    public Result<List<VSpecqualityAnalysisTop>> getDegradationSpecTop(@RequestBody SpecqualityQuery specqualityQuery) {
        try {
            if (StringUtils.isNotBlank(specqualityQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specqualityQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specqualityQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specqualityQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<VSpecqualityAnalysisTop> degradationSpecTop =
                    specqualityService.getDegradationSpecTop(user, specqualityQuery);
            return new Result<>(MessageEnum.SUCCESS, degradationSpecTop);
        } catch (Exception e) {
            logger.error("专线质差分析-劣化TOP出错 error -> ", e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping(value = "/getSpecAnalysisList")
    
    public Result<List<VSpecqualityAnalysisInfo>> getSpecAnalysisList(@RequestBody SpecqualityListQuery specqualityListQuery) {
        try {
            if (StringUtils.isNotBlank(specqualityListQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specqualityListQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specqualityListQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specqualityListQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            if (Objects.isNull(specqualityListQuery.getPageNo())) {
                specqualityListQuery.setPageNo(1);
            }

            if (Objects.isNull(specqualityListQuery.getPageSize())) {
                specqualityListQuery.setPageSize(10);
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result result = new Result<>();
            VSpecqualityQualityMap resultPage = specqualityService.getSpecAnalysisList(user, specqualityListQuery);
            result.setCode(MessageEnum.SUCCESS.code());
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setData(resultPage);
            return result;
        } catch (Exception e) {
            logger.error("专线质差分析-专线分析列表出错 error => ", e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping(value = "/exportSpecAnalysisList")
    
    public void exportSpecAnalysisList(HttpServletResponse response,
                                       @RequestBody SpecqualityEventListQuery specqualityListQuery) throws Exception {
        try {
            if (StringUtils.isNotBlank(specqualityListQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specqualityListQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specqualityListQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specqualityListQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    throw new Exception(MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            if (Objects.isNull(specqualityListQuery.getPageNo())) {
                specqualityListQuery.setPageNo(1);
            }

            if (Objects.isNull(specqualityListQuery.getPageSize())) {
                specqualityListQuery.setPageSize(10);
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new Exception(MessageEnum.LOGIN_NO.lable());
            }
            specqualityService.exportSpecAnalysisList(user, response, specqualityListQuery);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询中断路径分析事件列表出错 error=> ", e);
            throw new Exception(MessageEnum.FAIL.lable());
        }
    }


    @GetMapping("/exportSpecAnalysis")
    
    public void exportSpecAnalysis(SpecqualityListQuery specqualityListQuery) {
        specqualityService.exportSpecAnalysis(specqualityListQuery);
    }

    @PostMapping(value = "/getSpecEventList")
    
    public Result<MyPage<VSpecqualityEventInfo>> getSpecEventList(@RequestBody SpecqualityEventListQuery specEventListQuery) {
        if (specEventListQuery.getPageNo() == null) {
            specEventListQuery.setPageNo(1);
        }
        if (specEventListQuery.getPageSize() == null) {
            specEventListQuery.setPageSize(3);
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<VSpecqualityEventInfo> specEventList = specqualityService.getSpecEventList(user,
                    specEventListQuery);
            MyPage<VSpecqualityEventInfo> resultData = super.toMyPage(specEventList, specEventList,
                    specEventListQuery.getPageSize());
            return new Result<>(MessageEnum.SUCCESS, resultData);
        } catch (Exception e) {
            logger.error("专线质差分析-专线分析事件列表出错=> {}", e.getMessage(), e);
            return new Result<>(MessageEnum.SYS_ERROR);
        }
    }
}
