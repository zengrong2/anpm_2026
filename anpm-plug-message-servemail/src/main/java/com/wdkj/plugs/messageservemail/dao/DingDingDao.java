package com.wdkj.plugs.messageservemail.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.ServeDingDing;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * @class: DingDingDao
 * @description: 钉钉数据层
 * @author: lh
 * @create: 2023-02-08 14:46
 **/

@Mapper
@Component
public interface DingDingDao {


    /**
     * 分页查询
     * @param orgIds
     * @param creatorId
     * @param keyWords
     * @param pageBounds
     * @return
     */
    PageList<ServeDingDing> list(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId, @Param("keyWords") String keyWords, PageBounds pageBounds);

    /**
     * 根据名称或机构id查询数据
     * @param orgId
     * @return
     */
    List<ServeDingDing> getServeDingDingByOrOrgId(@Param("orgId")Integer orgId);

    /**
     * 新增
     * @param dingDing
     * @return
     */
    int addServeDingDing(ServeDingDing dingDing);

    /**
     * 修改
     * @param dingDing
     * @return
     */
    int update(ServeDingDing dingDing);

    /**
     * 根据id查询数据
     * @param id
     * @return
     */
    ServeDingDing getServeDingDingById(Integer id);

    /**
     * 删除
     * @param ids
     * @return
     */
    int delete(Integer[] ids);
}
