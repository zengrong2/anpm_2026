package com.wdkj.plugs.messageservemail.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.ServeMail;

import java.util.List;

/**
 * @ClassName IPhysTopoService
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:11
 */
public interface IServeMailService {

    PageList<ServeMail> getPage(List<Integer> orgIds, Integer creatorId, String datas, String orgId, Integer pageNo, Integer pageSize);

    Integer saveOrUpdate(ServeMail mail, User user);

    List<ServeMail> getMailsByName(String name, Integer orgId);

    Integer getByIds(String[] idss);

    void delete(String[] idss);

    List<ServeMail> getByOrg(Integer orgId);
}
