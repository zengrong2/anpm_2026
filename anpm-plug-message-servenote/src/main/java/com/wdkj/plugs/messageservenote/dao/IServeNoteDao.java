package com.wdkj.plugs.messageservenote.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.model.po.ServeNote;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;


@Mapper
@Component
public interface IServeNoteDao {

    PageList<ServeNote> getPage(@Param("orgIds") List<Integer> orgIds, @Param("creatorId") Integer creatorId,
                                @Param("datas")  String datas, @Param("orgId")Integer orgId, PageBounds pageBounds);

    void save(@Param("note")ServeNote note);

    void update(@Param("note")ServeNote note);

    List<ServeNote> getNotesByName(@Param("name") String name, @Param("orgId")Integer orgId);

    Integer getByIds(@Param("idss")String[] idss);

    void delete(@Param("idss")String[] idss);

    List<ServeMail> getByOrg(@Param("orgId")Integer orgId);
}