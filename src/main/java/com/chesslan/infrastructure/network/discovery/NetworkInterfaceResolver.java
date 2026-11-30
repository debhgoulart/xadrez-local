package com.chesslan.infrastructure.network.discovery;

import com.chesslan.application.port.NetworkInterfacePort;
import com.chesslan.domain.model.DomainEnums.AdapterKind;
import com.chesslan.domain.model.NetworkAdapterInfo;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.InterfaceAddress;
import java.net.NetworkInterface;
import java.net.SocketException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Enumeration;
import java.util.List;
import java.util.Locale;

/**
 * Enumerates active IPv4 adapters including physical LAN and virtual VPN interfaces
 * (Radmin VPN, ZeroTier, Hamachi, Tailscale, WireGuard, OpenVPN).
 */
public final class NetworkInterfaceResolver implements NetworkInterfacePort {

    private static final Logger log = LoggerFactory.getLogger(NetworkInterfaceResolver.class);

    @Override
    public List<NetworkAdapterInfo> listActiveIpv4Adapters() {
        List<NetworkAdapterInfo> adapters = new ArrayList<>();
        try {
            Enumeration<NetworkInterface> interfaces = NetworkInterface.getNetworkInterfaces();
            if (interfaces == null) {
                return List.of();
            }
            while (interfaces.hasMoreElements()) {
                NetworkInterface nif = interfaces.nextElement();
                if (!nif.isUp() || nif.isLoopback()) {
                    continue;
                }
                for (InterfaceAddress ia : nif.getInterfaceAddresses()) {
                    InetAddress addr = ia.getAddress();
                    if (addr instanceof Inet4Address ipv4 && !ipv4.isLinkLocalAddress()) {
                        String ip = ipv4.getHostAddress();
                        String broadcast = ia.getBroadcast() != null ? ia.getBroadcast().getHostAddress() : null;
                        AdapterKind kind = classifyAdapter(nif.getName(), nif.getDisplayName(), ip);
                        adapters.add(new NetworkAdapterInfo(
                                nif.getName(),
                                nif.getDisplayName(),
                                ip,
                                broadcast,
                                kind
                        ));
                    }
                }
            }
        } catch (SocketException e) {
            log.warn("Failed to enumerate network interfaces", e);
        }

        adapters.sort(Comparator.comparingInt((NetworkAdapterInfo a) -> sortWeight(a.adapterKind()))
                .thenComparing(NetworkAdapterInfo::displayName));
        if (adapters.isEmpty()) {
            adapters.add(new NetworkAdapterInfo("lo", "Localhost (Loopback)", "127.0.0.1", "127.255.255.255", AdapterKind.OTHER));
        }
        return adapters;
    }

    static AdapterKind classifyAdapter(String name, String displayName, String ip) {
        String combined = ((name == null ? "" : name) + " " + (displayName == null ? "" : displayName))
                .toLowerCase(Locale.ROOT);
        if (combined.contains("radmin") || combined.contains("zerotier") || combined.contains("hamachi")
                || combined.contains("tailscale") || combined.contains("tun") || combined.contains("tap")
                || combined.contains("wireguard") || combined.contains("vpn")
                || ip.startsWith("26.") || ip.startsWith("25.") || ip.startsWith("100.")) {
            return AdapterKind.VIRTUAL_VPN;
        }
        if (combined.contains("eth") || combined.contains("en") || combined.contains("wl")
                || combined.contains("wi-fi") || combined.contains("wifi")
                || combined.contains("ethernet") || combined.contains("realtek") || combined.contains("intel")) {
            return AdapterKind.PHYSICAL_LAN;
        }
        return AdapterKind.OTHER;
    }

    private static int sortWeight(AdapterKind kind) {
        return switch (kind) {
            case PHYSICAL_LAN -> 0;
            case VIRTUAL_VPN -> 1;
            case OTHER -> 2;
        };
    }
}
