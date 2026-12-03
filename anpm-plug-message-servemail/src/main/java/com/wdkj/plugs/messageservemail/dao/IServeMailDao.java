package com.wdkj.plugs.messageservemail.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.ServeMail;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;


@Mapper
@Component
public interface IServeMailDao {

    PageList<ServeMail> getPage(@Param("orgIds") List<Integer> orgIds,@Param("creatorId") Integer creatorId,
                                @Param("datas")  String datas,@Param("orgId")String orgId, PageBounds pageBounds);

    void save(@Param("mail")ServeMail mail);

    void update(@Param("mail")ServeMail mail);

    List<ServeMail> getMailsByName(@Param("name") String name, @Param("orgId") Integer orgId);

    Integer getByIds(@Param("idss")String[] idss);

    void delete(@Param("idss")String[] idss);

    List<ServeMail> getByOrg(@Param("orgId")Integer orgId);
}