package edu.cjsy.labres.service;

import edu.cjsy.labres.domain.User;

/** 登录认证服务。 */
public interface AuthService {

    User login(String username, String password);
}
