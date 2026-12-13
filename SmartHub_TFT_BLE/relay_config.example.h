#pragma once

// Copy to relay_config.h locally. Never share that file or a firmware image
// containing a real token. The relay must be deployed separately.
#define SMARTHUB_RELAY_HOST "your-worker.your-subdomain.workers.dev"
#define SMARTHUB_RELAY_DEVICE_TOKEN "replace_with_a_random_url_safe_device_token"

// Insert a trusted root CA PEM for the deployed endpoint, including the
// BEGIN/END CERTIFICATE lines. Keep this trust anchor current.
static const char SMARTHUB_RELAY_CA[] = R"PEM(
-----BEGIN CERTIFICATE-----
REPLACE_WITH_TRUSTED_ROOT_CA
-----END CERTIFICATE-----
)PEM";
