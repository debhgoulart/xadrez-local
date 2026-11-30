package com.chesslan.domain.model;

import com.chesslan.domain.model.DomainEnums.AdapterKind;

import java.util.Objects;

/**
 * Active IPv4 network interface candidate for hosting or discovery.
 */
public record NetworkAdapterInfo(
        String interfaceName,
        String displayName,
        String ipv4Address,
        String broadcastAddress,
        AdapterKind adapterKind
) {
    public NetworkAdapterInfo {
        Objects.requireNonNull(interfaceName, "interfaceName must not be null");
        Objects.requireNonNull(displayName, "displayName must not be null");
        Objects.requireNonNull(ipv4Address, "ipv4Address must not be null");
        Objects.requireNonNull(adapterKind, "adapterKind must not be null");
    }

    public String formattedLabel() {
        String kindLabel = switch (adapterKind) {
            case VIRTUAL_VPN -> "VPN/Virtual";
            case PHYSICAL_LAN -> "LAN";
            case OTHER -> "Rede";
        };
        return "%s [%s] — %s".formatted(displayName, kindLabel, ipv4Address);
    }
}
