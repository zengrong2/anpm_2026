package com.wdkj.plugs.alarm.list.service.socket;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.alarm.list.service.EngineAlarmServer;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.websocket.*;
import jakarta.websocket.server.*;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * @ClassName FaultWebSocketController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2020/8/3 10:03
 * <p>
 * 注意：这个类 不能被 AOP 切面拦截 ，不然就会报错。
 */
@Component
@ServerEndpoint("/faultSocket/{token_id}")
public class FaultWebSocketServer implements ApplicationContextAware, InitializingBean {
    private static Logger logger = LoggerFactory.getLogger(FaultWebSocketServer.class);
    /**
     * 以用户的sessionID为key，WebSocket为对象保存起来
     */
    public static Map<String, Session> webSocketMap = new ConcurrentHashMap<>(512);
    /**
     * 以用户的sessionID为key，将请求参数保存
     */
    public static Map<String, FaultBigVersionQuery> paramMap = new ConcurrentHashMap<>(512);

    /***
     * 是否有新告警的产生通过告警ID来区分
     */
    public static Map<String, Integer> newAlarmMap = new ConcurrentHashMap<>(512);

    private ApplicationContext applicationContext;

    /**
     * 会话
     */
    public Session session;

    private static IUserQueryService userService;

    private static EngineAlarmServer engineAlarmServer;

    private static IOrgQueryService orgQueryService;

    public void setUserService(IUserQueryService userService) {
        FaultWebSocketServer.userService = userService;
    }

    public void setEngineAlarmServer(EngineAlarmServer engineAlarmServer) {
        FaultWebSocketServer.engineAlarmServer = engineAlarmServer;
    }


    public void setOrgQueryService(IOrgQueryService orgQueryService) {
        FaultWebSocketServer.orgQueryService = orgQueryService;
    }

    /**
     * 建立连接
     *
     * @param session
     */
    @OnOpen
    public void onOpen(@PathParam("token_id") String token_id, Session session) {
        this.session = session;
        try {
            //保存当前会话
            webSocketMap.put(session.getId(), session);
            logger.info("websocket -> sessionId：" + session.getId() + "建立连接。");
        } catch (Exception e) {
            logger.error("websocket -> 建立会话失败" + e.getMessage(), e);
        }
    }

    /**
     * 收到客户端的消息
     *
     * @param message 消息
     */
    @OnMessage
    public void onMessage(String message, Session session) {
        try {
            //将参数保存
            logger.info("websocket -> sessionId:" + session.getId() + " 请求参数：" + message);
            FaultBigVersionQuery reqPojo = JsonUtils.json2pojo(message, FaultBigVersionQuery.class);
            paramMap.put(session.getId(), reqPojo);
//            sendMessageTo(reqPojo,session);
            logger.info("websocket -> paramMap size:" + paramMap.size());
        } catch (Exception e) {
            logger.error("websocket -> 转换参数错误！" + e.getMessage(), e);
        }
    }

    public void sendMessageTo(FaultBigVersionQuery reqPojo, Session session) {
        try {
            if (session == null || !session.isOpen()) {
                if (session != null) {
                    paramMap.remove(session.getId());
                }
                return;
            }
            logger.info("websocket -> 定时推送数据--sessionId:" + session.getId());
            if (reqPojo.getUserId() == null) {
                logger.error("sendMessageTo reqPojo.userId is null");
                return;
            }
            User user = userService.findByUserId(reqPojo.getUserId());
            if (user == null) {
                logger.error("user is null,userId:" + reqPojo.getUserId());
                return;
            }
            //获得组织id集合
            //List<Integer> orgIds = user.getOrg().getChildrenIds();
//            PageList<Map<String, Object>> list = faultService.getFaultListForBigVersion(user, reqPojo, reqPojo.getPageNo(), reqPojo.getPageSize());
            PageList<EngineAlarmVo> list = engineAlarmServer.page(user, reqPojo);
            Result<?> result = new Result<>(MessageEnum.SUCCESS, toMyPage(list, list, reqPojo.getPageSize()));
            String json = JsonUtils.obj2json(result);
            if (session == null || !session.isOpen()) {
                if (session != null) {
                    paramMap.remove(session.getId());
                }
                return;
            }
            session.getAsyncRemote().sendText(json);
        } catch (Exception e) {
            logger.error("websocket -> 查询故障列表错误" + e.getMessage(), e);
        }
    }

    private MyPage toMyPage(PageList<?> data, Object object, int pageSize) {

        MyPage myPage = new MyPage();
        myPage.setCurrent(data.getPaginator().getPage());
        myPage.setPages(data.getPaginator().getTotalPages());
        myPage.setRecords(object);
        myPage.setSize(pageSize);
        myPage.setTotal(data.getPaginator().getTotalCount());
        return myPage;
    }

    public void sendMessageToAll(Integer report_id) {
        try {
            if (webSocketMap != null && webSocketMap.size() > 0) {
                Iterator<Map.Entry<String, Session>> iterator = webSocketMap.entrySet().iterator();
                while (iterator.hasNext()) {
                    Map.Entry<String, Session> next = iterator.next();
                    Session session = next.getValue();
                    if (session == null || !session.isOpen()) {
                        if (session != null) {
                            paramMap.remove(session.getId());
                        }
                        //删除已经断开的会话
                        iterator.remove();
                    } else {
                        FaultBigVersionQuery reqPojo = paramMap.get(session.getId());
                        if (reqPojo == null || reqPojo.getUserId() == null) {
                            logger.error("sendMessageTo reqPojo.userId is null");
                            return;
                        }
                        User user = userService.findByUserId(reqPojo.getUserId());
                        if (user == null) {
                            logger.error("user is null,userId:" + reqPojo.getUserId());
                            return;
                        }
                        List<Integer> orgIds = new LinkedList<>();
                        Integer roleRange = user.getRoleRange();
                        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                                orgIds = user.getOrg().getChildrenIds();
                            }
                        }
                        if (reqPojo.getOrgId() != null) {
                            orgIds = orgQueryService.findChildrenOrgAndDepartById(reqPojo.getOrgId(), user);
                        }
                        //获得组织id集合
                        reqPojo.setOrgs(orgIds);
                        reqPojo.setReportId(report_id);
                        reqPojo.setReportState(null);

//                        PageList<Map<String, Object>> list = faultService.getFaultListForBigVersion(user, reqPojo, 1, 1);
                        reqPojo.setPageNo(1);
                        reqPojo.setPageSize(1);
                        reqPojo.setExportExcelOperate(true);

                        // 默认old的告警信息数据
                        Integer oldAlarmId = newAlarmMap.getOrDefault(session.getId(), -1);

                        PageList<EngineAlarmVo> list = engineAlarmServer.page(user, reqPojo);
                        if (CollectionUtils.isEmpty(list)) {
                            list = new PageList(Collections.EMPTY_LIST, new Paginator(1, 1, 1));
                        } else {
                            synchronized (newAlarmMap) {
                                // 始终保持最新的数据
                                Integer id = list.get(0).getId();
                                if (!oldAlarmId.equals(id)) {
                                    newAlarmMap.put(session.getId(), id);
                                } else {
                                    // 等于就值为空值
                                    list = new PageList(Collections.EMPTY_LIST, new Paginator(1, 1, 1));
                                }
                            }
                        }
                        Result<?> result = new Result<>(MessageEnum.SUCCESS, toMyPage(list, list, reqPojo.getPageSize()));
                        String json = JsonUtils.obj2json(result);
                        session.getAsyncRemote().sendText(json);
                        logger.info("websocket -> 有新的故障产生，故障id:{}，当前连接数：{}", report_id, webSocketMap.size());
                    }
                }
            } else {
                logger.info("websocket -> webSocketMap为空:{}", webSocketMap.size());
            }
        } catch (Exception e) {
            logger.error("websocket -> 新增故障主动推送错误 error=>", e);
        }
    }

    /**
     * 连接关闭
     */
    @OnClose
    public void onClose() {
        try {
            logger.error("websocket -> sessionId:" + this.session.getId() + "关闭了连接。");
            webSocketMap.remove(this.session.getId());
            paramMap.remove(this.session.getId());
        } catch (Exception e) {
            logger.error("websocket -> 连接关闭错误" + e.getMessage(), e);
        }
    }

    @OnError
    public void onError(Session session, Throwable error) {
        logger.error("websocket -> 错误" + error.getMessage(), error);
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.applicationContext = applicationContext;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        logger.info("初始化  websocket 类 FaultWebSocketServer ----- ");
        setEngineAlarmServer(applicationContext.getBean(EngineAlarmServer.class));
        setUserService(applicationContext.getBean(IUserQueryService.class));
        setOrgQueryService(applicationContext.getBean(IOrgQueryService.class));
    }
}
