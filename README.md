# shadowjig Hubitat integrations

This repository contains Hubitat Package Manager (HPM) packages. The HPM
repository catalog is [repository.json](repository.json); each package has
its own manifest and files under `drivers/`.

## Packages

- [Harmony-NG Hub Parent](drivers/harmony-ng-hubitat/README.md) — activity
  switches for the Harmony-NG Hub.

## Add this repository to HPM

In HPM Settings, add this custom repository URL:

`https://raw.githubusercontent.com/shadowjig/shadowjig-hubitat-integrations/main/repository.json`

You can also install a package directly with its manifest URL; see its
README. Future packages can be added to `repository.json` without changing
the URL of this repository catalog.

## Maintainers

Add each future package to the `packages` array in `repository.json` and
point its `location` to a public package manifest. Keep existing manifest
and driver URLs stable for HPM updates. The Harmony-NG package includes
Apache-2.0 license and attribution files in its own directory.
