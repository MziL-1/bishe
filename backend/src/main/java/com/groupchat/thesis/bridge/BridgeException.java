package com.groupchat.thesis.bridge;

/** Node 协同服务调用失败（映射为 HTTP 502）。 */
public class BridgeException extends RuntimeException {

  public BridgeException(String message, Throwable cause) {
    super(message, cause);
  }
}
