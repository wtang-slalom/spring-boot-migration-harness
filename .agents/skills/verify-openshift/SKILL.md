---
name: verify-openshift
description: Validates OpenShift 4.22 K8s manifests, health probes, and relative hostnames for StatefulSets.
---

# /verify-openshift Playbook

1. Check K8s files in `k8s/` or `helm/`.
2. Verify base images are upgraded to `registry.access.redhat.com/ubi9/openjdk-21-runtime`.
3. Verify that liveness/readiness probes point to `/actuator/health/liveness` and `/actuator/health/readiness`.
4. Ensure namespaces are NOT hardcoded so services use namespace-relative DNS names (e.g., `solr`, `rabbitmq`) to connect cleanly per namespace (DEV, QA, UAT, PROD).
