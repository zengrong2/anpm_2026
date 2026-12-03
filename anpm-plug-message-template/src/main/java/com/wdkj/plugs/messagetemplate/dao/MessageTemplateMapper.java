package com.wdkj.plugs.messagetemplate.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.MessageTemplateQuery;
import com.wdkj.plugs.model.po.MessageTemplatePo;
import com.wdkj.plugs.model.vo.MessageTemplateVO;
import com.wdkj.plugs.model.vo.MessageTemplateVarliableVO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 消息模板持久化接口
 *
 * @author WuJuncheng
 * @date 2021/07/19
 */
@Mapper
public interface MessageTemplateMapper {
    /**
     * 新增记录
     *
     * @param messageTemplate 消息模板持久化对象
     * @return 操作成功记录数
     */
    int insert(MessageTemplatePo messageTemplate);

    /**
     * 删除记录
     *
     * @param ids 主键集合
     * @return 操作成功记录数
     */
    int deleteByPrimaryKey(@Param("ids") List<Integer> ids);

    /**
     * 更新记录
     *
     * @param messageTemplate 消息模板持久化对象
     * @return 操作成功记录数
     */
    int updateByPrimaryKey(MessageTemplatePo messageTemplate);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    MessageTemplatePo selectByPrimaryKey(Integer id);

    /**
     * 根据条件查询结果集
     *
     * @param messageTemplate 消息模板持久化对象
     * @param pageBounds      分页对象
     * @return 消息模板视图对象集合
     */
    PageList<MessageTemplateVO> selectBySelective(@Param("messageTemplate") MessageTemplateQuery messageTemplate,
                                                  PageBounds pageBounds);

    /**
     * 查询消息变量集合
     *
     * @return 消息模板变量视图对象集合
     * @param type
     */
    List<MessageTemplateVarliableVO> selectVariables(@Param("type") Integer type);

    /**
     * 检查同一组织名称是否存在
     *
     * @param messageTemplate 消息模板持久化对象
     * @return 消息模板变量视图对象
     */
    Integer checkName(@Param("messageTemplate") MessageTemplateQuery messageTemplate);
}