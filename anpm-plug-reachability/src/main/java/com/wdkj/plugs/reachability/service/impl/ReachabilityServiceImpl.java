package com.wdkj.plugs.reachability.service.impl;

import com.wdkj.plugs.reachability.dao.mysql.IReachabilityDao;
import com.wdkj.plugs.reachability.service.IReachabilityService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * @ClassName ArriveVerifyServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
@Transactional(rollbackFor = Exception.class)
public class ReachabilityServiceImpl implements IReachabilityService {
    @Autowired
    private IReachabilityDao reachabilityDao;
    @Override
    public Integer getSysGetherByCode(String code) {

        return reachabilityDao.getSysGetherByCode(code);
    }
    @Override
    public Integer getSysGetherByProbeIp(String probeIp) {

        return reachabilityDao.getSysGetherByProbeIp(probeIp);
    }
//    @Autowired
//    private IReachabilityDao arriveVerifyDao;
//    @Autowired
//    private IClickArriveVerifyDao clickMessageConfigDao;
//
//    @Override
//    public PageList<VMessageUser> getUserList(List<Integer> orgIds, Integer creatorId, Integer orgId, String keywords, Integer pageNo, Integer pageSize) {
//        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
//        return arriveVerifyDao.getUserList(orgIds,creatorId,orgId,keywords,pageBounds);
//    }

}
