package com.wdkj.plugs.setting.web;

import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.setting.service.IDefaultManagerService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @作者: luosh
 * @创建时间: 2021/04/01
 * @描述: 默认值管理接口控制器
 * @备注:
 */
@RestController
@RequestMapping("/defvalue")

public class DefaultManager extends MController {


    private static final Logger logger = LoggerFactory.getLogger(DefaultManager.class);


    @Autowired
    private IDefaultManagerService defaultManagerService;


    /**
     * 获取探针监控
     *
     * @return 返回探针监控配置值
     */
    @GetMapping("/getProbeMonitor")
    
    public Result<DefProbeMonitor> getProbeMonitor(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.getProbeMonitor();
    }

    /**
     * 修改探针监控
     *
     * @param def 默认值配置对象
     * @return 返回修改结果信息
     */
    @PostMapping("/modifyProbeMonitor")
    
    public Result<String> modifyProbeMonitor(HttpServletRequest request, DefProbeMonitor def) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.modifyProbeMonitor(def);
    }

    /**
     * 获取紧急通知
     *
     * @return 返回紧急通知配置值
     */
    @GetMapping("/getUrgentNotice")
    
    public Result<DefUrgentNotice> getUrgentNotice(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.getUrgentNotice();
    }

    /**
     * 修改紧急通知
     *
     * @param def 默认值配置对象
     * @return 返回修改结果信息
     */
    @PostMapping("/modifyUrgentNotice")
    
    public Result<String> modifyUrgentNotice(HttpServletRequest request, DefUrgentNotice def) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.modifyUrgentNotice(def);
    }

    /**
     * 获取普通拨测
     *
     * @return 返回普通拨测配置值
     */
    @GetMapping("/getOrdinaryDialTest")
    
    public Result<DefOrdinaryDialTest> getOrdinaryDialTest(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.getOrdinaryDialTest();
    }

    /**
     * 修改普通拨测
     *
     * @param def 默认值配置对象
     * @return 返回修改结果信息
     */
    @PostMapping("/modifyOrdinaryDialTest")
    
    public Result<String> modifyOrdinaryDialTest(HttpServletRequest request, DefOrdinaryDialTest def) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.modifyOrdinaryDialTest(def);
    }

    /**
     * 获取高频监控
     *
     * @return 返回高频监控配置值
     */
    @GetMapping("/getHighFrequencyMonitor")
    
    public Result<DefHighFrequencyMonitor> getHighFrequencyMonitor(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.getHighFrequencyMonitor();
    }

    /**
     * 修改高频监控
     *
     * @param def 默认值配置对象
     * @return 返回修改结果信息
     */
    @PostMapping("/modifyHighFrequencyMonitor")
    
    public Result<String> modifyHighFrequencyMonitor(HttpServletRequest request, DefHighFrequencyMonitor def) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.modifyHighFrequencyMonitor(def);
    }

    /**
     * 获取中继采集
     *
     * @return 返回中继采集配置值
     */
    @GetMapping("/getRelayCollect")
    
    public Result<DefRelayCollect> getRelayCollect(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.getRelayCollect();
    }

    /**
     * 修改中继采集
     *
     * @param def 默认值配置对象
     * @return 返回修改结果信息
     */
    @PostMapping("/modifyRelayCollect")
    
    public Result<String> modifyRelayCollect(HttpServletRequest request, DefRelayCollect def) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        return this.defaultManagerService.modifyRelayCollect(def);
    }


    /**
     * @param request
     * @param param 父编码的值
     * @return
     */
    @PostMapping("/getCodeTableChildInfos")
    
    
    public Result<List<Map<String, Object>>> getCodeTableChildInfos(HttpServletRequest request, @RequestBody JSONObject param) {
        String parentType = param.getString("parentType");
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Map<String, Object>> codeTableChildList = defaultManagerService.getCodeTableChildInfos(parentType);
        Result<List<Map<String, Object>>> result = new Result();
        result.setData(codeTableChildList);
        result.setCode(MessageEnum.SUCCESS.code());
        result.setMsg(MessageEnum.SUCCESS.lable());
        return result;
    }


    @PostMapping("/updateCodeTables")
//    
    
    public Result<?> updateCodeTables(HttpServletRequest request, String codes) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Result result = new Result();
        try {
            String resultStr = this.defaultManagerService.bactchUpdateCodeTables(codes);
            if(StringUtils.isNotEmpty(resultStr)){
                result.setCode(MessageEnum.FAIL.code());
                result.setMsg(resultStr);
            }else{
                result.setCode(MessageEnum.SUCCESS.code());
            }
        } catch (Exception e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            e.printStackTrace();
        }
        return result;
    }

    @PostMapping("/sysUpdateCodeTables")
//    
    
    public Result<Void> sysUpdateCodeTables(HttpServletRequest request, String codes) {
        User user = Context.getCurrentUser(request);
        if (Objects.isNull(user)) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        Result result = new Result();
        try {
            this.defaultManagerService.bactchUpdateCodeTables(codes);
            result.setCode(MessageEnum.SUCCESS.code());
        } catch (Exception e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            e.printStackTrace();
        }
        return result;
    }

    @PostMapping("/getCodeDataTableConfigByKey")
    
    
    public Result<Void> getCodeDataTableConfigByKey(String key, @RequestParam(value = "parentKey", required = false) String parentKey) {
        try {
            CodeTable data = this.defaultManagerService.getSysCodeTableParam(key, parentKey);
            return new Result(MessageEnum.SUCCESS.code(), data);
        } catch (Exception e) {
            logger.error("getCodeDataTableConfigByKey: ", e);
            return new Result(MessageEnum.FAIL);
        }
    }


    @PostMapping("/initLanguage")
    public Result<Void> initLanguage() {
        try {
            defaultManagerService.initLanguage();
            return new Result(MessageEnum.SUCCESS.code());
        } catch (Exception e) {
            return new Result(MessageEnum.FAIL);
        }
    }

}
