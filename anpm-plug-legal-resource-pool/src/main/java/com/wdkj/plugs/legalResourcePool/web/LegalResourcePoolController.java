package com.wdkj.plugs.legalResourcePool.web;

import com.alibaba.fastjson.JSON;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.legalResourcePool.service.ILegalResourcePoolService;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.po.IllegalAccessAlarmProcessRecords;
import com.wdkj.plugs.model.po.LegalResourcePool;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.vo.LegalResourcePoolVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@RestController
@RequestMapping("/legalresourcepool")

public class LegalResourcePoolController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(LegalResourcePoolController.class);
    @Autowired
    private ILegalResourcePoolService legalResourcePoolService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @PostMapping("/list")
    public Result<?> list(@RequestBody LegalResourcePoolQuery legalResourcePoolQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<LegalResourcePoolVo> list = legalResourcePoolService.getPageList(legalResourcePoolQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), legalResourcePoolQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/insert")
    
    public Result<?> insert(LegalResourcePool legalResourcePool, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = legalResourcePoolService.checkParam(legalResourcePool);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            // 保存用户输入的IP信息
            legalResourcePool.copyAttributeToShow();
            legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
            return legalResourcePoolService.insert(legalResourcePool);
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/update")
    
    public Result<?> update(@Validated({ValidationOrder.class, DefaultGroups.class, UpdateGroups.class}) @ModelAttribute LegalResourcePool legalResourcePool, HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = legalResourcePoolService.checkParam(legalResourcePool);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            // 保存用户输入的IP信息
            legalResourcePool.copyAttributeToShow();
            legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
            return legalResourcePoolService.update(legalResourcePool);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDetail")
    
    public Result<?> getDetail(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (id == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }
            LegalResourcePoolVo legalResourcePool = legalResourcePoolService.queryDataById(id);
            if (Objects.nonNull(legalResourcePool)) {
                // 替换用户输入的值
                legalResourcePool.copyAttribute();
            }
            return new Result<>(MessageEnum.SUCCESS, legalResourcePool);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/delete")
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }
            return legalResourcePoolService.delete(ids);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/getIllegalAccessAlarmSwitch")
    
    public Result<Void> getIllegalAccessAlarmSwitch() {
        try {
            CodeTable data = legalResourcePoolService.getIllegalAccessAlarmSwitch();
            return new Result(MessageEnum.SUCCESS.code(), data);
        } catch (Exception e) {
            logger.error("getCodeDataTableConfigByKey: ", e);
            return new Result(MessageEnum.FAIL);
        }
    }


    @PostMapping("/updateIllegalAccessAlarmSwitch")
    
    
    public Result<?> updateIllegalAccessAlarmSwitch(HttpServletRequest request, Integer id, Integer status) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Result result = new Result();
        try {
            return legalResourcePoolService.updateIllegalAccessAlarmSwitch(id, status);
        } catch (Exception e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            e.printStackTrace();
        }
        return result;
    }

    /**
     * 更新资源池
     *
     * @param request
     * @return
     */
    @PostMapping("/updateResourcePool")
    
    public Result<?> updateResourcePool(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            return legalResourcePoolService.updateResourcePool(false);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @SuppressWarnings("unchecked")
    @GetMapping("/excelExport")
    
    public void excelExport(HttpServletRequest request, HttpServletResponse response, LegalResourcePoolQuery legalResourcePoolQuery) {
        legalResourcePoolService.excelExport(legalResourcePoolQuery, response, request);
    }

    /**
     * 导入excel
     *
     * @param files
     * @return
     */
    @PostMapping("/readExcel")
    
    public Result<VExcel> readExcel(HttpServletRequest request, MultipartFile files) throws ServiceException {

        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            return legalResourcePoolService.readExcel(files, request);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (Exception e) {
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.SYS_ERROR.code());
            logger.info("repeat-readExcel,error={}", e.getMessage());
            e.printStackTrace();

        }
        return result;
    }

    /**
     * 模板文件下载
     *
     * @return
     */
    @PostMapping("/download")
    
    public void download(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = Context.getCurrentUser(request);
        if (user == null) {throw new ParamException(MessageEnum.LOGIN_NO.lable());}
        try {
            legalResourcePoolService.excelFile(response, null, new ArrayList<>());
        } catch (Exception e) {
            logger.info("repeat-readExcel,error={}", e.getMessage());
            e.printStackTrace();

        }
    }

    /**
     * 重复excel数据导出
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/repeatExcelExport")
    
    
    public void repeatExcelExport(HttpServletRequest request, HttpServletResponse response,
                                  String jsonStr) throws Exception {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(MessageEnum.LOGIN_NO.lable());
            }
            legalResourcePoolService.repeatExcelExport(request, response, jsonStr);
        } catch (Exception e) {
            logger.error("repeat-repeatExcelExport,error:{}", e.getMessage());
        }

    }

    /**
     * 保存excel数据
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/readExcelSave")
    
    
    public Result<VExcel> readExcelSave(HttpServletRequest request, String jsonStr) {
        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VExcel excelPojo = JSON.parseObject(jsonStr, VExcel.class);
            return legalResourcePoolService.excelInsert(excelPojo.getExcleList());
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcelSave,error={}", e.getMessage());

        } catch (Exception e) {
            result.setCode(MessageEnum.SYS_ERROR.code());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            logger.info("repeat-readExcelSave,error={}", e.getMessage());
            e.printStackTrace();

        }
        return result;
    }


    /**
     * 获取故障链路路由（拓扑图）
     *
     * @param alarmId 故障路由（拓扑图）查询参数
     * @return 返回获取故障链路路由（拓扑图）数据列表
     */
    @PostMapping("/getTopologyByAlarmId")
    
    
    public Result<List<FaultLinkRouteResult>> getTopologyByAlarmId(HttpServletRequest request, Integer alarmId) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            return new Result<>(MessageEnum.SUCCESS, legalResourcePoolService.getTopologyByAlarmId(alarmId));
        } catch (Exception e) {
            logger.error("getFaultLinkRoute Error = > ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 添加故障信息历史
     *
     * @param request 请求对象
     * @param submit  故障信息历史提交参数
     * @return 返回添加结果
     */
    @PostMapping("/saveProceRecord")
    
    public Result<?> saveProceRecord(HttpServletRequest request, TecentHistorySubmit submit) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            legalResourcePoolService.inertTecentHistory(user, submit);
            LogContent data = new LogContent();
            data.setId(submit.getReportId() != null ? String.valueOf(submit.getReportId()) : "");
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code(), submit.getTab());
        } catch (Exception e) {
            logger.error("inertTecentHistory Error -> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获取故障处理记录
     *
     * @return 返回故障处理记录分页列表
     */
    @PostMapping("getIllegalAccessAlarmProcessRecordsListByAlarmId")
    
    
    public Result<?> getIllegalAccessAlarmProcessRecordsListByAlarmId(HttpServletRequest request, Integer pageNo, Integer pageSize,
                                                                      Integer reportId) {
        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            PageList<IllegalAccessAlarmProcessRecords> list = legalResourcePoolService.getIllegalAccessAlarmProcessRecordsListByAlarmId(reportId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query getDealReportList List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
