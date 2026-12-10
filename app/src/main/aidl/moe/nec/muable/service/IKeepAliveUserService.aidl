package moe.nec.muable.service;

interface IKeepAliveUserService {
    void destroy() = 16777114;
    String applyKeepAlive(String packageName, int pid) = 1;
    int getUid() = 2;
}
