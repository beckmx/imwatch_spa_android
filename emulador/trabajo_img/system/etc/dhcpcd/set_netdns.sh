#!/system/bin/sh

for DNS_INDEX in 1 2; do
    setprop net.dns${DNS_INDEX} "$(getprop dhcp.ss1vnet0.dns${DNS_INDEX})"
done
