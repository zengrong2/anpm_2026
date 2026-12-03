package com.wdkj.plugs.snmptask.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.RpingTask;
import com.wdkj.plugs.model.po.RpingTaskImportDataRecordPO;
import com.wdkj.plugs.model.po.SysDialConfigImportDataRecordPO;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.model.vo.VRingVo;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.snmptask.service.IRpingExportExcelService;
import com.wdkj.plugs.snmptask.service.IRpingImportExcelService;
import com.wdkj.plugs.snmptask.service.IRpingTaskService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/*import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;*/

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * snmp任务管理
 */
@RestController
@RequestMapping("/rpingtask")
//@Api(tags = "Rping任务")
public class RpingTaskController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(RpingTaskController.class);

    @Autowired
    private IRpingTaskService rpingTaskService;
    @Autowired
    private IRpingExportExcelService rpingExportExcelService;
    @Autowired
    private IRpingImportExcelService rpingImportExcelService;
     @Autowired
    public IOrgQueryService orgQueryService;


    /**
     * rping任务查询
     *
     * @return
     */
    @PostMapping("/queryRpingTasklist")
//    @ApiOperation(value = "api.Inquire", tags = "api.rping", httpMethod = "POST", notes = "api.Inquire")
    public Result<?> queryRpingTasklist(@RequestBody RpingQuery rpingQuery, HttpServletRequest request) {

        try {
            if (rpingQuery.getPageNo() == null || rpingQuery.getPageSize() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            if (rpingQuery.getOrgId() != null && !"".equals(rpingQuery.getOrgId())) {
                rpingQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(Integer.parseInt(rpingQuery.getOrgId()), user));
            }else{
                rpingQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user));
            }

            PageList<VRingVo> list = rpingTaskService.queryRpingTasklist(rpingQuery, user);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VRingVo>(list), rpingQuery.getPageSize()));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query rping task List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 添加任务
     *
     * @param rpingTask
     * @return
     */
//    @ApiOperation(value = "api.saveOrUpdateRpingTask", tags = "api.rping", httpMethod = "POST", notes = "api.saveOrUpdateRpingTask")
    @PostMapping("/saveOrUpdateRpingTask")
    public Result<?> saveOrUpdateRpingTask(@RequestBody RpingTask rpingTask, HttpServletRequest request) {
        if (rpingTask == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            //验证参数
            String paramsResult = checkParams(rpingTask);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            //处理本对端地址空格
            rpingTask.setShowLocalIp(rpingTask.getShowLocalIp().trim());
            rpingTask.setShowPeerIp(rpingTask.getShowPeerIp().trim());

            //唯一性验证
            if(rpingTaskService.checkUnique(rpingTask)>0){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rping.unique"));
            }

            //新增设备任务需要判断该设备任务数是否已达到阈值
            if (rpingTask.getTaskId() == null){
                Integer maxNum = rpingTaskService.queryDeviceRpingLimitNum();
                Integer devTaskNum = rpingTaskService.queryDeviceRpingNum(rpingTask.getDeviceId());
                if(devTaskNum>=maxNum){
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rping.device.task.limit"));
                }
            }

            // 保存用户输入的值
            rpingTask.setCreatorId(user.getId());
            rpingTaskService.saveOrUpdateRpingTask(rpingTask);
            LogContent data = new LogContent();
            data.setId(rpingTask.getTaskId()+"");
            data.setName(rpingTask.getTaskCode());


            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 查询任务命令
     *
     * @param rpingQuery
     * @return
     */
//    @ApiOperation(value = "api.queryRpingCmd", tags = "api.rping", httpMethod = "POST", notes = "api.queryRpingCmd")
    @PostMapping("/queryRpingCmd")
    public Result<?> queryRpingCmd( @RequestBody RpingQuery rpingQuery, HttpServletRequest request) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<VRingCmd>  result = rpingTaskService.queryRpingCmd(rpingQuery);
            return new Result<>(MessageEnum.SUCCESS, result, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("queryRpingCmd Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 查询任务详情
     *
     * @param rpingQuery
     * @return
     */
//    @ApiOperation(value = "api.queryRpingTaskById", tags = "api.rping", httpMethod = "POST", notes = "api.queryRpingTaskById")
    @PostMapping("/queryRpingTaskById")
    public Result<?> queryRpingTaskById( @RequestBody RpingQuery rpingQuery, HttpServletRequest request) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            RpingTask rpingTask = rpingTaskService.queryRpingTaskById(rpingQuery.getTaskId());

            return new Result<>(MessageEnum.SUCCESS, rpingTask, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("queryRpingTaskById Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 查询设备端口ip
     */
//    @ApiOperation(value = "api.queryDeviceIpList", tags = "api.rping", httpMethod = "POST", notes = "api.queryDeviceIpList")
    @PostMapping("/queryDeviceIpList")
    public Result<?> queryDeviceIpList(@RequestBody RpingTask rpingTask, HttpServletRequest request){
       try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
           List<String>  result = rpingTaskService.queryDeviceIpList(rpingTask.getDeviceId());
            return new Result<>(MessageEnum.SUCCESS, result, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("queryRpingCmd Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getRpingTaskFrequency")
//    @ApiOperation(value = "api.getRpingTaskFrequency", tags = "api.rping", httpMethod = "POST", notes = "api.getRpingTaskFrequency")
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    public Result<?> getRpingTaskFrequency() {
        return new Result<>(MessageEnum.SUCCESS, rpingTaskService.getTaskFrequency());

    }

//    @ApiOperation(value = "api.delRpingTask", tags = "api.rping", httpMethod = "POST", notes = "api.delRpingTask")
    @PostMapping("/delRpingTask")
    public Result<?> delRpingTask(@RequestBody RpingQuery rpingQuery,HttpServletRequest request) {
        try {
            if (StringUtils.isEmpty(rpingQuery.getTaskIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            rpingTaskService.delRpingTask(rpingQuery.getTaskIds());
            return new Result(MessageEnum.SUCCESS,  EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            logger.error("rpingTask-delete,error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            logger.error("rpingTask-delete,error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

//    @ApiOperation(value = "api.pauseRpingTask", tags = "api.rping", httpMethod = "POST", notes = "api.pauseRpingTask")
    @PostMapping("/pauseRpingTask")
    public Result<?> pauseRpingTask(@RequestBody RpingQuery rpingQuery,HttpServletRequest request) {
        try {
            if (StringUtils.isEmpty(rpingQuery.getTaskIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            rpingTaskService.pauseRpingTask(rpingQuery.getTaskIds());
            return new Result(MessageEnum.SUCCESS,  EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            logger.error("rpingTask-pause,error=>", e);
        } catch (Exception e) {
            logger.error("rpingTask-pause,error=>", e);
        }
        return new Result(MessageEnum.FAIL);
    }

//    @ApiOperation(value = "api.startRpingTask", tags = "api.rping", httpMethod = "POST", notes = "api.startRpingTask")
    @PostMapping("/startRpingTask")
    public Result<?> startRpingTask(@RequestBody RpingQuery rpingQuery,HttpServletRequest request) {
        try {
            if (StringUtils.isEmpty(rpingQuery.getTaskIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            rpingTaskService.startRpingTask(rpingQuery.getTaskIds());
            return new Result(MessageEnum.SUCCESS,  EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            logger.error("rpingTask-pause,error=>", e);
        } catch (Exception e) {
            logger.error("rpingTask-pause,error=>", e);
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 模板下载
     */
    @PostMapping("/download")
//    @ApiOperation(value = "api.download", tags = "api.rping", httpMethod = "POST", notes = "api.download")
    public void download(HttpServletResponse response) {
        try {
            rpingImportExcelService.download(response);
        } catch (Exception e) {
            logger.error("download templeate rping.xlsx  Error={}", e.getMessage());
        }
    }

    @PostMapping("/readExcel")
//    @ApiOperation(value = "api.import", tags = "api.rping", httpMethod = "POST", notes = "api.import")
    public Result<?> readExcel(MultipartFile file, HttpServletRequest request) {
        try {

            //文件校验
            fileFormatCheck("xlsx", file);

            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            VRpingExcel excelPojo = rpingImportExcelService.readExcel(file, request);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL, StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 保存excel数据
     *
     * @return
     */
    @PostMapping("/readExcelSave")
//    @ApiOperation(value = "api.SaveExcelData", tags = "api.rping", httpMethod = "POST", notes = "api.SaveExcelData")
    public Result<?> readExcelSave(Integer recordId, HttpServletRequest request) {
        try {

            logger.info("导入文件数据recordId={}", recordId);
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }

            RpingTaskImportDataRecordPO rpingTaskImportDataRecordPO = rpingImportExcelService.getById(recordId);
            if (Objects.isNull(rpingTaskImportDataRecordPO)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }

            VRpingExcel excelPojo = JsonUtils.json2pojo(rpingTaskImportDataRecordPO.getContent(), VRpingExcel.class);
            if (Objects.isNull(excelPojo) || CollectionUtils.isEmpty(excelPojo.getExcleList())) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_SUCCESS_ENPTY_ERROR.lable());
            }
            rpingImportExcelService.excelSave(excelPojo.getExcleList(), request, user);
            rpingImportExcelService.delete(recordId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("readExcelSave Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 重复excel数据导出
     *
     * @param response
     * @return
     */
    @PostMapping("/repeatExcelExport")
//    @ApiOperation(value = "api.Export", tags = "api.rping", httpMethod = "POST", notes = "api.Export")
    public void repeatExcelExport(HttpServletResponse response, Integer recordId) {
        try {
            RpingTaskImportDataRecordPO rpingTaskImportDataRecordPO = rpingImportExcelService.getById(recordId);
            if (Objects.isNull(rpingTaskImportDataRecordPO)) {
                throw new RuntimeException(MessageEnum.PARAMETER_ERROR.lable());
            }
            VRpingExcel excelPojo = JsonUtils.json2pojo(rpingTaskImportDataRecordPO.getContent(), VRpingExcel.class);
            rpingExportExcelService.repeatExcelExport(response, excelPojo.getRepeatVoList());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Export  repeatExcel  Error={}", e.getMessage());
        }
    }


    /**
     * rping任务导出Excel文件
     */
//    @ApiOperation(value = "api.Export", tags = "api.rping", httpMethod = "POST", notes = "api.Export")
    @PostMapping("/excelExport")
    public void excelExport(@RequestBody RpingQuery rpingQuery, HttpServletRequest request) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(localeMessage.getMessage("backup.NotLoggedIn"));
            }
            if (rpingQuery.getOrgId() != null && !"".equals(rpingQuery.getOrgId())) {
                rpingQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(Integer.parseInt(rpingQuery.getOrgId()), user));
            }else{
                rpingQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user));
            }
            rpingExportExcelService.excelExport(rpingQuery,user);

        } catch (Exception e) {
            e.printStackTrace();
            logger.error("excelExportAll rpingTask.xlsx Error={}", e.getMessage());
        }
    }

    private String checkParams(RpingTask rpingTask) {

        if (rpingTask.getOrgId() == null) {
            return localeMessage.getMessage("rping.orgId.empty");
        }
        if (rpingTask.getDeviceId() == null) {
            return localeMessage.getMessage("rping.deviceId.empty");
        }
        if (rpingTask.getGetherId() == null) {
            return localeMessage.getMessage("rping.getherId.empty");
        }
        if (rpingTask.getDialInterval() == null) {
            return localeMessage.getMessage("rping.dialInterval.empty");
        }
        if (rpingTask.getPacketNum() == null) {
            return localeMessage.getMessage("rping.packetNum.empty");
        }
        if (rpingTask.getPacketSize() == null) {
            return localeMessage.getMessage("rping.packetSize.empty");
        }
        if (rpingTask.getTimeout() == null) {
            return localeMessage.getMessage("rping.timeout.empty");
        }
        if (rpingTask.getShowLocalIp() == null) {
            return localeMessage.getMessage("rping.localIp.empty");
        }
        if (rpingTask.getShowPeerIp() == null) {
            return localeMessage.getMessage("rping.peerIp.empty");
        }
        return null;
    }

}
