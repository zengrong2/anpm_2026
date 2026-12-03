package com.wdkj.plugs.messageservenote.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.model.po.ServeNote;

import java.util.List;

/**
 * @ClassName IPhysTopoService
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:11
 */
public interface IServeNoteService {

    PageList<ServeNote> getPage(List<Integer> orgIds, Integer creatorId, String datas, Integer orgId, Integer pageNo, Integer pageSize);

    Integer saveOrUpdate(ServeNote note);

    List<ServeNote> getNotesByName(String name, Integer orgId);

    Integer getByIds(String[] idss);

    void delete(String[] idss);

    List<ServeMail> getByOrg(Integer orgId);
}
