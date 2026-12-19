#!/usr/bin/env python3
import concurrent.futures
import subprocess
import sys
import yaml

def run_migration_subagent(service_path):
    print(f"Starting subagent migration for: {service_path}")
    cmd = ["agy", "/migrate-service", service_path]
    try:
        res = subprocess.run(cmd, capture_output=True, text=True, check=True)
        return {"service": service_path, "status": "PASS", "output": res.stdout}
    except Exception as e:
        return {"service": service_path, "status": "FAIL", "error": str(e)}

def main():
    with open("fleet-manifest.yaml", "r") as f:
        manifest = yaml.safe_load(f)

    waves = manifest.get("waves", {})
    for wave_id, services in sorted(waves.items()):
        print(f"\n=== Executing Migration Wave {wave_id} ===")
        with concurrent.futures.ThreadPoolExecutor(max_workers=4) as executor:
            results = list(executor.map(run_migration_subagent, services))

        failed = [r for r in results if r["status"] == "FAIL"]
        if failed and wave_id == 0:
            print(f"CRITICAL: Wave 0 Shared Starters failed: {failed}")
            sys.exit(1)
        elif failed:
            print(f"Wave {wave_id} finished with errors: {failed}")
        else:
            print(f"Wave {wave_id} completed successfully!")

if __name__ == "__main__":
    main()
