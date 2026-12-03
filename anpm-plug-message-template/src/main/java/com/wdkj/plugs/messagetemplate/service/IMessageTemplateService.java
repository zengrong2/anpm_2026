package com.wdkj.plugs.messagetemplate.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.MessageTemplateQuery;
import com.wdkj.plugs.model.vo.MessageTemplateVO;
import com.wdkj.plugs.model.vo.MessageTemplateVarliableVO;

import java.util.List;

/**
 * 消息模板业务接口
 *
 * @author WuJuncheng
 * @date 2021/07/19
 */
public interface IMessageTemplateService {
    /**
     * 查询模板消息列表
     *
     * @param user                 当前登录用户
     * @param messageTemplateQuery 消息模板请求对象
     * @return 消息模板视图对象集合
     */
    PageList<MessageTemplateVO> listMessageTemplate(User user, MessageTemplateQuery messageTemplateQuery);

    /**
     * 获取消息模板信息
     *
     * @param id 消息模板ID
     * @return 消息模板视图对象
     */
    MessageTemplateVO getMessageTemplateInfo(Integer id);

    /**
     * 添加消息模板
     *
     * @param user            当前登录用户
     * @param messageTemplate 消息模板对象
     * @return 操作记录数
     */
    int add(User user, MessageTemplateVO messageTemplate);

    /**
     * 更新模板消息
     *
     * @param user            当前登录用户
     * @param messageTemplate 消息模板对象
     * @return 操作记录数
     */
    int update(User user, MessageTemplateVO messageTemplate);

    /**
     * 删除模板消息
     *
     * @param ids 模板消息ID集合
     * @return 操作记录数
     */
    int delete(List<Integer> ids);

    /**
     * 查询消息变量集合
     *
     * @return 消息模板变量视图对象集合
     * @param type
     */
    List<MessageTemplateVarliableVO> variables(Integer type);

    /**
     * 检查是否存在记录
     *
     * @param user                 当前登录用户
     * @param messageTemplateQuery 消息模板请求对象
     * @return true：存在记录，false：不存在记录
     */
    boolean exist(User user, MessageTemplateQuery messageTemplateQuery);

    /**
     * 检查是否相同名称
     *
     * @param user                 当前登录用户
     * @param messageTemplateQuery 消息模板请求对象
     * @return true：存在，false：不存在
     */
    boolean checkName(User user, MessageTemplateQuery messageTemplateQuery);

    /**
     * 检查是否存在系统内置模板
     *
     * @param ids 模板消息ID集合
     * @return true：存在，false：不存在
     */
    boolean isSystemTemplate(List<Integer> ids)throws Exception;
}
