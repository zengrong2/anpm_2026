package com.wdkj.plugs.wifi.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.WifiAnalysisBatchDeleteQuery;
import com.wdkj.plugs.model.bo.WifiAnalysisPageQuery;
import com.wdkj.plugs.model.bo.WifiAnalysisProportionQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.WifiReportRecordInfo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.wifi.service.IWifiAnalysisService;
import com.wdkj.plugs.wifi.vo.WifiAnalysisVO;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/15
 * 描述：
 */
@RestController
@RequestMapping("/wifi/analysis")

public class AnpmWifiAnalysisController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(AnpmWifiAnalysisController.class);
    @Resource
    private IWifiAnalysisService wifiAnalysisService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    public IUserQueryService userQueryService;

    /**
     * 列表查询
     *
     * @return
     */
    @PostMapping("/page/list")
    
    public Result<?> list(@RequestBody WifiAnalysisPageQuery req, HttpServletRequest request) {
        try {
            req.validation();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //不查询统计项
            PageList<WifiAnalysisVO> list = wifiAnalysisService.pageSortList(user, req);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), req.getPageSize()));
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 企业等级占比查询方法
     *
     * @return
     */
    @PostMapping("/findWifiProportion")
    
    public Result<?> findWifiRecordProportion(@RequestBody WifiAnalysisProportionQuery req, HttpServletRequest request) {
        try {
            req.validation();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List data = wifiAnalysisService.findWifiRecordProportion(user, req);
            return new Result<>(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController findWifiRecordProportion Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 查询详细wifi记录数据
     *
     * @return
     */
    @GetMapping("/findById")
    
    public Result<?> findById(@RequestParam("id") Integer id, @RequestParam(value = "uuid", required = false) String uuid) {
        try {
            if (Objects.isNull(id)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("wifi.RICBE"));
            }
            List<WifiReportRecordInfo> data = wifiAnalysisService.findById(id, uuid);
            return new Result<>(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController findById Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 删除wifi记录数据
     *
     * @return
     */
    @PostMapping("/delete")
    
    public Result<?> delete(@RequestParam("id") Integer id, @RequestParam(value = "uuid", required = false) String uuid) {
        try {
            if (Objects.isNull(id)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("wifi.RICBE"));
            }
            wifiAnalysisService.delete(id, uuid);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController delete Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 删除wifi记录数据
     *
     * @return
     */
    @PostMapping("/batchDelete")
    
    public Result<?> batchDelete(@RequestBody WifiAnalysisBatchDeleteQuery wifiAnalysisBatchDeleteQuery) {
        try {
            if(null == wifiAnalysisBatchDeleteQuery){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("wifi.RICBE"));
            }
            if(CollectionUtils.isEmpty(wifiAnalysisBatchDeleteQuery.getList())){
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("wifi.RICBE"));
            }
            wifiAnalysisService.batchDelete(wifiAnalysisBatchDeleteQuery.getList());
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController delete Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 更新wifi数据
     *
     * @return
     */
    @GetMapping("/updateWifi")
    public Result<?> updateWifi() {
        try {
            wifiAnalysisService.updateWifi();
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("AnpmWifiAnalysisController updateWifi Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
