package dev.a6300.companion.core;

/**
 * What the camera link is doing right now. One enum, one owner (CameraController),
 * rendered by whichever screen is on top.
 */
public enum Phase {
    CONNECTING("连接中"),
    IDLE("等待拍摄"),
    VIEWFINDER("取景中"),
    CAPTURE("发现新照片"),
    DOWNLOADING("传输中"),
    ERROR("相机无响应"),
    CLOSING("正在收尾"),
    DISCONNECTED("未连接");

    public final String label;

    Phase(String label) {
        this.label = label;
    }
}
