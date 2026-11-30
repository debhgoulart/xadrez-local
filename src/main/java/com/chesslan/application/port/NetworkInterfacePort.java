package com.chesslan.application.port;

import com.chesslan.domain.model.NetworkAdapterInfo;

import java.util.List;

/**
 * Enumerates active IPv4 adapters (physical LAN and virtual VPNs such as Radmin VPN).
 */
public interface NetworkInterfacePort {
    List<NetworkAdapterInfo> listActiveIpv4Adapters();
}
