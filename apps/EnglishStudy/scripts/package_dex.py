"""Repack AAPT2 resources with a DEX using consistent ZIP local/central headers."""
import sys
import zipfile
from pathlib import Path

resource_apk, dex, destination = map(Path, sys.argv[1:])
with zipfile.ZipFile(resource_apk) as source, zipfile.ZipFile(destination, "w") as output:
    for original in source.infolist():
        data = source.read(original.filename)
        entry = zipfile.ZipInfo(original.filename, original.date_time)
        entry.compress_type = original.compress_type
        entry.external_attr = original.external_attr
        output.writestr(entry, data)
    output.write(dex, "classes.dex", compress_type=zipfile.ZIP_STORED)
