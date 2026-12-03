package com.wdkj.plugs.alarm.list.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.alarm.list.config.RestRequestConfig;
import com.wdkj.plugs.alarm.list.service.EngineAlarmServer;
import com.wdkj.plugs.alarm.list.service.FaultPromptServer;
import com.wdkj.plugs.alarm.list.service.FaultService;
import com.wdkj.plugs.alarm.list.service.socket.FaultWebSocketServer;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.FaultLinkRouteQuery;
import com.wdkj.plugs.model.bo.MessagePromptQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmEventQuery;
import com.wdkj.plugs.model.po.ReportVoiceDefPo;
import com.wdkj.plugs.model.to.FaultDealRecordResult;
import com.wdkj.plugs.model.to.FaultLinkResult;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.vo.AlarmBackVo;
import com.wdkj.plugs.model.vo.ResultData;
import com.wdkj.plugs.model.vo.VNodeTopologyResult;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmCleanVo;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.model.vo.alarm.EngineRouteAlarmCleanVo;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.sort.FaultSortFieldEnum;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;

import io.swagger.v3.oas.annotations.tags.Tag;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.util.IOUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;


import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.*;

/**
 * @作者: luosh
 * @创建时间: 2021/03/22
 * @描述:
 * @备注:
 */
@RestController
@RequestMapping("/fault")

public class FaultController extends MController {
    protected static final Logger logger = LoggerFactory.getLogger(FaultController.class);

    //是否是科来接口
    @Value("${kelai.enable:false}")
    boolean isKelai;
    //科来接口回调地址
    @Value("${kelai.fault-callback-url:}")
    String kelaiFaultCallback;
    @Value("${kelai.service-id:}")
    String serviceId;
    public static final int FIGURE_62 = 62;
    @Autowired
    private FaultService faultService;
    @Resource
    private FaultPromptServer faultPromptServer;
    @Resource
    private EngineAlarmServer engineAlarmServer;

    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    private LocaleMessage localeMessage;


    /**
     * 获取故障清单列表
     *
     * @param request 请求对象
     * @param query   大版本故障清单查询参数
     * @return 返回大版本故障清单列表
     */
    @PostMapping("/getAlarmList")

    public Result<?> getAlarmList(@RequestBody FaultBigVersionQuery query, HttpServletRequest request) {
        try {
            if (StringUtils.isNotBlank(query.getStartTime()) &&
                    StringUtils.isNotBlank(query.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(query.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(query.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
        } catch (DateTimeParseException e) {
            logger.error("故障清单查询报错 ， error => ", e);
            return new Result(MessageEnum.FAIL, MessageEnum.DATE_EROOR_EMPTY.lable());
        } catch (Exception e) {
            logger.error("故障清单查询报错 ， error => ", e);
        }
        return getFaultList(query.getPageNo(), query.getPageSize(), request, query);
    }

    /**
     * 获取大版本故障清单列表
     *
     * @param request 请求对象
     * @param query   大版本故障清单查询参数
     * @return 返回大版本故障清单列表
     */
    @PostMapping("/getFaultList")

    
    public Result<?> getFaultList(Integer pageNo, Integer pageSize,
                                  HttpServletRequest request, FaultBigVersionQuery query) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            if (pageNo == null) {
                pageNo = 1;
            }
            if (pageSize == null) {
                pageSize = 10;
            }
            query.setPageNo(pageNo);
            query.setPageSize(pageSize);

            List<Integer> orgIds = new LinkedList<>();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }
            if (query.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user);
            }
            query.setOrgs(orgIds);

            if (query.getQueryType() != null && query.getQueryType() == 1) {
                //弹窗
                if (query.getId() == null) {
                    DateTimeFormatter df = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
                    LocalDateTime now = LocalDateTime.now();
                    query.setStartTime(now.minusMinutes(1).format(df));
                    query.setEndTime(now.format(df));
                }
            }
            if (!SortFieldVerifyUtils.contrast(FaultSortFieldEnum.getList(), query.getFieldName(), query.getOrderBy())) {
                query.setFieldName(null);
                query.setOrderBy(null);
            }
            PageList<EngineAlarmVo> list = engineAlarmServer.page(user, query);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, list, pageSize), query.getTab());
        } catch (Exception e) {
            logger.error("Query getFaultListForBigVersion List Error=>", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /**
     * 告警弹框查询
     *
     * @param request 请求对象
     * @return 返回大版本故障清单列表
     */
    @PostMapping("/getFaultPrompt")

    
    public Result<?> getFaultPrompt(HttpServletRequest request, Integer id, Integer brominId, Integer degminId,
                                    @RequestParam(required = false, defaultValue = "") String label) {
        Map<String, Object> map = new HashMap<>(12);
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String currentTokenId = label;
            if (StringUtils.isBlank(label)) {
                currentTokenId = UUID.randomUUID().toString();
            }
            List<Integer> orgIds = new LinkedList<>();
            Integer userId = null;
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                userId = user.getId();
            }
            // 加上数据权限的查询
            orgIds.addAll(orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user));


            map.put("broPro", Collections.EMPTY_LIST);
            map.put("degPro", Collections.EMPTY_LIST);
            map.put("hintPro", Collections.EMPTY_LIST);
            map.put("reqUuid", currentTokenId);
            int total = 0;

            // 查询是否配置的弹窗，配置了才查询
            MessagePromptQuery prompt = faultPromptServer.getPrompt(user.getId());

            // 配置的弹窗才查询数据
            if (prompt.getPopFlagBreak() == 1) {
                brominId = faultPromptServer.getParamByBrominId(currentTokenId);
                List<Integer> faults1 = new LinkedList<>();
                faults1.add(1);
                List<Map<String, Object>> bro = faultService.getAlarmPro(userId, orgIds, null, brominId, null, faults1, 1);
                bro = faultPromptServer.transformInterrupt(bro, currentTokenId);
                total += bro.size();
                map.put("broPro", bro);
            } else {
//                faultPromptServer.clearInterrupt(currentTokenId);
            }


            // 配置的弹窗才查询数据
            if (prompt.getPopFlagDegradation() == 1) {
                degminId = faultPromptServer.getParamByDegminId(currentTokenId);
                List<Integer> faults2 = new LinkedList<>();
                faults2.add(2);
                faults2.add(3);
                // 时延丢包劣化
                faults2.add(4);
                List<Map<String, Object>> deg = faultService.getAlarmPro(userId, orgIds, null, null, degminId, faults2, 2);
                deg = faultPromptServer.transformDeterioration(deg, currentTokenId);
                total += deg.size();
                map.put("degPro", deg);
            } else {
//                faultPromptServer.clearDeterioration(currentTokenId);
            }

            // 配置的弹窗才查询数据
            if (prompt.getPopFlagElse() == 1) {
                // 获取缓存的数据
                id = faultPromptServer.getParamById(currentTokenId);

                List<Integer> faults3 = new LinkedList<>();
                faults3.add(7);
                faults3.add(8);
                // 专线拥塞
                faults3.add(9);
                // 端口告警
                faults3.add(10);
                // 采集器告警
                faults3.add(11);
                //非法接入告警
                faults3.add(12);
                // 端口状态交警
                faults3.add(13);
                if (!CollectionUtils.isEmpty(orgIds)) {
                    orgIds.add(0);
                }
                List<Map<String, Object>> hint = faultService.getAlarmPro(userId, orgIds, id, null, null, faults3, 3);
                hint = faultPromptServer.transformOther(hint, currentTokenId);
                total += hint.size();
                map.put("hintPro", hint);
            } else {
//                faultPromptServer.clearOther(currentTokenId);
            }
            map.put("total", total);
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("Query getFaultPrompt List Error=>", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /**
     * 获取故障处理记录
     *
     * @return 返回故障处理记录分页列表
     */
    @PostMapping("getDealReportList")

    
    public Result<?> getDealReportList(HttpServletRequest request, Integer pageNo, Integer pageSize,
                                       Integer reportId) {
        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            PageList<FaultDealRecordResult> list = faultService.getDealReportList(reportId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query getDealReportList List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 写入响应
     * <p>直接写入响应流</p>
     *
     * @param response 响应流对象
     * @param result   标准响应类型枚举
     */
    public static void writeResult(HttpServletResponse response, MessageEnum result) {
        FaultController.writeResult(response, new Result<>(result));
    }

    /**
     * 写入响应
     * <p>直接写入响应流</p>
     *
     * @param response 响应流对象
     * @param result   响应消息对象
     */
    public static void writeResult(HttpServletResponse response, Object result) {
        if (Objects.nonNull(result)) {
            OutputStream stream = null;
            try {
                stream = response.getOutputStream();
                response.setCharacterEncoding("UTF-8");
                response.setContentType("application/json;charset=UTF-8");
                byte[] bytes = JSON.toJSONString(result).getBytes();
                response.setContentLength(bytes.length);
                stream.write(bytes);
                stream.flush();
            } catch (IOException e) {
                e.printStackTrace();
                logger.error(e.getMessage(), e);
            } finally {
                IOUtils.closeQuietly(stream);
            }
        }
    }


    /**
     * 查询语音播放默认
     */
    @GetMapping("/getVoiceDef")

    public Result<?> getVoiceDef(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        ReportVoiceDefPo voiceDefPo = faultService.getVoiceDef(user.getId());
        return new Result<>(MessageEnum.SUCCESS, voiceDefPo);
    }

    /**
     * 路由波动路径拓扑图
     */
    @PostMapping("/fluctuationsTopo")

    public Result<?> fluctuationsTopo(HttpServletRequest request,
                                      @RequestBody List<LinkRoutePath> routePath) throws IOException, ClassNotFoundException {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VNodeTopologyResult tp = faultService.fluctuationsTopo(routePath, user);
            return new Result<>(MessageEnum.SUCCESS, tp);
        } catch (Exception e) {
            logger.error("FaultController --> 路由波动路径拓扑图 error =>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 新增或修改语音播放默认
     */
    @PostMapping("/saveOrupdateVoiceDef")

    
    public Result<?> saveOrupdateVoiceDef(HttpServletRequest request, ReportVoiceDefPo defPo) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        faultService.saveOrupdateVoiceDef(defPo);
        return new Result<>(MessageEnum.SUCCESS);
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
            faultService.inertTecentHistory(user, submit);
            LogContent data = new LogContent();
            data.setId(submit.getReportId() != null ? String.valueOf(submit.getReportId()) : "");
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code(), submit.getTab());
        } catch (Exception e) {
            logger.error("inertTecentHistory Error -> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 追加
     *
     * @param request 请求对象
     * @param submit  故障信息历史提交参数
     * @return 返回添加结果
     */
    @PostMapping("/append")

    public Result<?> append(HttpServletRequest request, TecentHistorySubmit submit) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            faultService.inertTecentHistory(user, submit);
            LogContent data = new LogContent();
            data.setId(submit.getReportId() != null ? String.valueOf(submit.getReportId()) : "");
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code(), submit.getTab());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("inertTecentHistory Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获取故障链路列表
     *
     * @return 返回故障链路分页数据列表
     */
    @PostMapping("/getFaultLinkList")

    
    public Result<?> getFaultLinkList(HttpServletRequest request, @RequestBody EngineAlarmEventQuery eventQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = new LinkedList<>();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }
            eventQuery.setOrgIds(orgIds);
            PageList<FaultLinkResult> list = faultService.getFaultLinkList(eventQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), eventQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("getFaultLinkList Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 获取故障链路列表
     *
     * @return 返回故障链路分页数据列表
     */
    @PostMapping("/getFaultLinkListByIds")

    
    public Result<?> getFaultLinkListByIds(HttpServletRequest request, String reportIds) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            Map<Integer, List<FaultLinkResult>> map = faultService.getFaultLinkListByIds(reportIds);
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("getFaultLinkList Error => ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    /**
     * 获取故障链路路由（拓扑图）
     *
     * @param query 故障路由（拓扑图）查询参数
     * @return 返回获取故障链路路由（拓扑图）数据列表
     */
    @PostMapping("/getFaultLinkRoute")
//

    
    public Result<List<FaultLinkRouteResult>> getFaultLinkRoute(HttpServletRequest request,
                                                                @RequestBody FaultLinkRouteQuery query, String isLog) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String tab = "";
            if (StringUtils.isNotEmpty(query.getTab())) {
                tab = query.getTab() + localeMessage.getMessage("alarmList.Indicators");
            }
            return new Result<>(MessageEnum.SUCCESS, faultService.getFaultLinkRoute(query, user), tab);
        } catch (Exception e) {
            logger.error("getFaultLinkRoute Error = > ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 屏蔽清除故障清单
     *
     * @return
     */
    @PostMapping("/shieldByIds")

    
    public Result<?> shieldById(HttpServletRequest request, String ids, Integer type, String tab) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isBlank(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("alarm.correctId"));
            }
            LogContent data = new LogContent();
            data.setId(ids);
            faultService.shieldRecoverById(ids, type);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code(), tab);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("getFaultLinkRoute Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 路由波动屏蔽清除故障清单
     *
     * @return
     */
    @PostMapping("/routeShieldByIds")

    
    public Result<?> routeShieldByIds(HttpServletRequest request, @RequestBody EngineRouteAlarmCleanVo routeAlarmCleanVo, String tab) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            faultService.routeShieldRecoverById(routeAlarmCleanVo);
            return new Result<>(MessageEnum.SUCCESS, EventTypeEnum.EVENT_TYPE_SEVEN.code(), tab);
        } catch (Exception e) {
            logger.error("getFaultLinkRoute Error => ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 屏蔽清除故障清单
     *
     * @return
     */
    @PostMapping("/recoveryByIds")

    
    public Result<?> recoveryByIds(HttpServletRequest request, @RequestBody EngineAlarmCleanVo alarmCleanVo, String tab) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            faultService.shieldRecover(alarmCleanVo);
            return new Result<>(MessageEnum.SUCCESS, EventTypeEnum.EVENT_TYPE_SEVEN.code(), tab);
        } catch (Exception e) {
            logger.error("getFaultLinkRoute Error =>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获取消息提醒
     *
     * @return
     */
    @PostMapping("/getPrompt")

    public Result<?> getPrompt(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            Map<String, Object> map = faultService.getPrompt(user.getId());
            if (CollectionUtils.isEmpty(map)) {
                map = Collections.EMPTY_MAP;
            }
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("prompt Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 设置消息提醒
     *
     * @return
     */
    @PostMapping("/setPrompt")

    
    public Result<?> setPrompt(HttpServletRequest request, MessagePromptQuery prompt) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String currentToken = Context.getCurrentToken(request);
            faultService.setPrompt(user.getId(), prompt);
            faultPromptServer.cancelPrompt(prompt, currentToken);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("prompt Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 导出故障清单Xlsx
     *
     * @param userAgent 用户代理信息
     * @param request   请求对象
     * @param response  响应对象
     * @param export    导出参数
     */
    @PostMapping("/exportFaultXlsx")

    public void exportFaultXlsx(
            @RequestHeader(name = "User-Agent", required = false, defaultValue = StringUtils.EMPTY) String userAgent,
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody FaultBigVersionQuery export) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return;
            }
            List<Integer> orgIds = new LinkedList<>();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }
            if (export.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(export.getOrgId(), user);
            }
            export.setOrgs(orgIds);
            faultService.exportFaultXlsx(user, userAgent, response, export);
        } catch (Exception e) {
            logger.error("故障清单--FaultController--exportFaultXlsx error=> ", e);
            FaultController.writeResult(response, new Result<>(MessageEnum.FAIL, Objects.nonNull(e.getMessage())
                    ? e.getMessage()
                    : e.toString().substring(e.toString().lastIndexOf(".") + 1)
            ));
        }

    }

    /**
     * 导出故障清单Xlsx
     *
     * @param request  请求对象
     * @param response 响应对象
     * @param export   导出参数
     */
    @PostMapping("/exportFaultLinkList")

    public void exportFaultLinkList(
            HttpServletRequest request,
            HttpServletResponse response,
            @RequestBody EngineAlarmEventQuery export) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new Exception(MessageEnum.LOGIN_NO.lable());
            }
            faultService.exportFaultLinkList(export, response);

        } catch (Exception e) {
            logger.error("故障清单--FaultController--exportFaultLinkList error=> ", e);
            FaultController.writeResult(response, new Result<>(MessageEnum.FAIL, Objects.nonNull(e.getMessage())
                    ? e.getMessage()
                    : e.toString().substring(e.toString().lastIndexOf(".") + 1)
            ));
        }
    }


    /**
     * 有新故障产生，调用websocket
     *
     * @param
     * @Return com.cba.core.entity.module.Result
     * @date 2020/8/5
     */
    @SuppressWarnings({"rawtypes", "unchecked"})
    @PostMapping("/newFault")
    public Result<?> newFault(Integer reportId) {
        try {
            logger.info("[收到告警推送任务]-----------------fault/newFault?reportId:{}", reportId);
            FaultWebSocketServer faultWebSocketServer = new FaultWebSocketServer();
            faultWebSocketServer.sendMessageToAll(reportId);
            //如果是科来接口的话,这个是第三方接口，我们使用时默认关闭。
            if (isKelai) {
//                logger.info("科来回调开关是否开启: {}", isKelai);
//                logger.info("科来回调url: {}", kelaiFaultCallback);
                //创建请求头
                HttpHeaders headers = new HttpHeaders();
                headers.setContentType(MediaType.APPLICATION_JSON);
                headers.add("serviceId", serviceId);
                String url = kelaiFaultCallback;
                if (StringUtils.isBlank(url)) {
                    logger.error("科来回调url不能为空:{}", kelaiFaultCallback);
                } else {
//                    if (!url.startsWith("http://") || !url.startsWith("https://")) {
//                        logger.error("科来回调url请以http://开头:{}", url);
//                    } else {
                    // TODO 这里需要重新书写
                    AlarmBackVo alarm = faultService.getAlarmByReportId(reportId);
                    String jsonString = "";
                    if (alarm != null) {
                        jsonString = JSONObject.toJSONString(alarm);
                    }
                    HttpEntity<String> entity = new HttpEntity(jsonString, headers);
                    RestTemplate restTemplateHttps = new RestTemplate(RestRequestConfig.httpComponentsClientHttpRequestFactory());
                    ResponseEntity<ResultData> result = restTemplateHttps.postForEntity(url, entity, ResultData.class);
                    boolean success = result.getBody().isSuccess();
                    logger.info(result.toString());
                    if (success) {
                        logger.info("科来回调调用成功:url->{},相关告警信息:{}", url, alarm.toString());
                    } else {
                        logger.info("科来回调调用失败:url->{},相关告警信息:{}", url, alarm.toString());
                        logger.error(result.getStatusCode().toString());
                        logger.error(result.getHeaders().toString());
                        logger.error(result.getBody().toString());
                        logger.error("科来回调调用失败--结束");
                    }
//                    }
                }
            }
//			logger.error("有新故障产生，调用websocket");
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            if (isKelai) {
                logger.error("科来回调调用失败{}", e.getMessage(), e);
            } else {
                logger.error("有新故障产生，调用websocket失败" + e.getMessage(), e);
            }
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

//    @PostMapping("/testFaultCall")
//
//    public Result testFaultCall() {
//        ResponseEntity<ResultData> result = null;
//        try {
//            //如果是科来接口的话,这个是第三方接口，我们使用时默认关闭。
//            if (isKelai) {
////                logger.info("科来回调开关是否开启: {}", isKelai);
////                logger.info("科来回调url: {}", kelaiFaultCallback);
//                //创建请求头
//                HttpHeaders headers = new HttpHeaders();
//                headers.setContentType(MediaType.APPLICATION_JSON);
//                headers.add("serviceId", serviceId);
//                String url = kelaiFaultCallback;
//
//                if (StringUtils.isBlank(url)) {
//                    logger.error("科来回调url不能为空:{}", kelaiFaultCallback);
//                } else {
////                    if (!url.startsWith("http://") || !url.startsWith("https://")) {
////                        logger.error("科来回调url请以http://开头:{}", url);
////                    } else {
//                    AlarmBackVo alarm = new AlarmBackVo();
//                    alarm.setId(0);
//                    alarm.setLinkIds("2,3,4");
//                    String jsonString = JSONObject.toJSONString(alarm);
//                    HttpEntity<String> entity = new HttpEntity(jsonString, headers);
//                    result = restTemplate.postForEntity(url, entity, ResultData.class);
//                    boolean success = result.getBody().isSuccess();
//                    logger.info(result.toString());
//                    if (success) {
//                        logger.info("科来回调调用成功");
//                    } else {
//                        logger.error("科来回调调用失败--开始");
//                        logger.error(result.getStatusCode().toString());
//                        logger.error(result.getHeaders().toString());
//                        logger.error(result.getBody().toString());
//                        logger.error("科来回调调用失败--结束");
//                    }
////                    }
//                }
//            }
////			logger.error("有新故障产生，调用websocket");
//            String message="仅供测试,serviceId为"+serviceId+",result为"+result.toString();
//            return new Result<>(MessageEnum.SUCCESS,message);
//        } catch (Exception e) {
//            if (isKelai) {
//                logger.error("科来回调调用失败{}", e.getMessage(), e);
//            }
//            logger.error("有新故障产生，调用websocket失败" + e.getMessage(), e);
//            return new Result<>(MessageEnum.FAIL,e.getMessage());
//        }
//    }

    @SuppressWarnings("rawtypes")
    @PostMapping("/testFault")
    public ResultData testFault(@RequestBody AlarmBackVo alarm) {
        try {
            return ResultData.success(alarm);
        } catch (Exception e) {
            logger.error("有新故障产生，调用websocket失败" + e.getMessage(), e);
        }
        return ResultData.fail(500, localeMessage.getMessage("alarmList.fail"));
    }

}
