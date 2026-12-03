package com.wdkj.plugs.reachability.service;


/**
 * @ClassName IReachabilityService
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
public interface IReachabilityService {
    Integer getSysGetherByCode(String code);

    Integer getSysGetherByProbeIp(String probeIp);

//    PageList<VMessageUser> getUserList(List<Integer> orgIds, Integer creatorId, Integer orgId, String keywords, Integer pageNo, Integer pageSize);

}
