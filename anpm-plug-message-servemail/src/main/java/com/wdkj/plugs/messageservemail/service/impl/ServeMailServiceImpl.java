package com.wdkj.plugs.messageservemail.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.ServeMail;
import com.wdkj.plugs.messageservemail.dao.IServeMailDao;
import com.wdkj.plugs.messageservemail.service.IServeMailService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;
import java.util.List;

/**
 * @ClassName PhysTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ServeMailServiceImpl implements IServeMailService {

    @Autowired
    private IServeMailDao serveMailDao;
    @Autowired
    private ISecretKeyService secretKeyService;
    @Override
    public PageList<ServeMail> getPage(List<Integer> orgIds, Integer creatorId, String datas, String orgId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<ServeMail>  page = serveMailDao.getPage(orgIds,creatorId,datas,orgId,pageBounds);
        return page;
    }
    @Override
    public Integer saveOrUpdate(ServeMail mail, User user) {
//        加密保存
        mail.setEmailPwd(secretKeyService.enAnddeByServer(mail.getEmailPwd(), 1));
        mail.setEmailUser(secretKeyService.enAnddeByServer(mail.getEmailUser(), 1));
        if(mail.getId()==null){
            mail.setCreateTime(new Date());
            serveMailDao.save(mail);
        }else{
            serveMailDao.update(mail);
        }
        return mail.getId();
    }

    @Override
    public List<ServeMail> getMailsByName(String name, Integer orgId) {
        return serveMailDao.getMailsByName(name, orgId);
    }

    @Override
    public Integer getByIds(String[] idss) {
        return serveMailDao.getByIds(idss);
    }

    @Override
    public void delete(String[] idss) {
        serveMailDao.delete( idss);
    }

    @Override
    public List<ServeMail> getByOrg(Integer orgId) {
        return serveMailDao.getByOrg(orgId);
    }
}
