package com.groupchat.thesis.common;

/** 资源归属校验失败（映射为 HTTP 403）。 */
public class ForbiddenException extends RuntimeException {

  public ForbiddenException(String message) {
    super(message);
  }
}
