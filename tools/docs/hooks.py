"""MkDocs hooks for the Cambium docs site.

The docs are written to read on GitHub: pages link each other relatively, and link out of docs/ to source files,
module READMEs and the top-level README/CHANGELOG/CONTRIBUTING/RELEASING. This hook makes the same files a site
without changing them:

* on_files adds the top-level files as generated pages (README.md becomes the home page), so there is one copy of
  each, not a site copy that drifts.
* on_page_markdown rewrites each relative link by the repository path it points at: into docs/ (or to a generated
  page) it becomes a site-relative link, which MkDocs then validates; anywhere else in the repository it becomes a
  GitHub link. A link to a path that does not exist is left as it is, so the strict build reports it.
"""

import os
import posixpath
import re
from urllib.parse import unquote

from mkdocs.structure.files import File

REPO_URL = "https://github.com/sdybiec/EMF-Model-Evolution"
BRANCH = "main"

# Site page -> repository file it is generated from.
GENERATED = {
    "index.md": "README.md",
    "project/changelog.md": "CHANGELOG.md",
    "project/contributing.md": "CONTRIBUTING.md",
    "project/releasing.md": "RELEASING.md",
}
_GENERATED_BY_REPO_PATH = {repo: site for site, repo in GENERATED.items()}

# Markdown links/images: [text](target) or ![alt](target "title"), and HTML src/href attributes.
_MD_LINK = re.compile(r'(\]\()(<?)([^)\s>]+)(>?)((?:\s+"[^"]*")?\))')
_HTML_ATTR = re.compile(r'(\b(?:src|href)=")([^"]+)(")')
_FENCE = re.compile(r'^\s*(```|~~~)')


def _repo_root(config):
    return os.path.dirname(os.path.abspath(config.config_file_path))


def on_files(files, config):
    root = _repo_root(config)
    for site_path, repo_path in GENERATED.items():
        with open(os.path.join(root, repo_path), encoding="utf-8") as f:
            files.append(File.generated(config, site_path, content=f.read()))
    return files


def _is_bare_dir(root, repo_path):
    """A directory with no index page: GitHub shows it as a file listing, the site has nothing to show."""
    full = os.path.join(root, repo_path)
    return os.path.isdir(full) and not any(
        os.path.isfile(os.path.join(full, name)) for name in ("index.md", "README.md"))


def _rewrite(target, page_repo_path, page_site_path, root):
    if re.match(r'^[a-zA-Z][a-zA-Z0-9+.-]*:', target) or target.startswith(("#", "/")):
        return target  # absolute URL, mailto:, in-page anchor, or site-absolute: not ours to touch
    path, sep, fragment = target.partition("#")
    if not path:
        return target
    repo_target = posixpath.normpath(posixpath.join(posixpath.dirname(page_repo_path), unquote(path)))
    suffix = sep + fragment

    if repo_target in _GENERATED_BY_REPO_PATH:
        site_target = _GENERATED_BY_REPO_PATH[repo_target]
    elif (repo_target == "docs" or repo_target.startswith("docs/")) and not _is_bare_dir(root, repo_target):
        site_target = repo_target[len("docs/"):] or "."
    else:
        full = os.path.join(root, repo_target)
        if not os.path.exists(full):
            return target  # broken in the repository too: leave it for the strict build to report
        kind = "tree" if os.path.isdir(full) else "blob"
        return f"{REPO_URL}/{kind}/{BRANCH}/{repo_target}{suffix}"

    rel = posixpath.relpath(site_target, posixpath.dirname(page_site_path) or ".")
    if path.endswith("/") and not rel.endswith("/"):
        rel += "/"
    return rel + suffix


def on_page_markdown(markdown, page, config, files):
    root = _repo_root(config)
    site_path = page.file.src_uri
    repo_path = GENERATED.get(site_path, "docs/" + site_path)

    out, in_fence = [], False
    for line in markdown.split("\n"):
        if _FENCE.match(line):
            in_fence = not in_fence
        if not in_fence:
            line = _MD_LINK.sub(lambda m: m.group(1) + m.group(2)
                                + _rewrite(m.group(3), repo_path, site_path, root) + m.group(4) + m.group(5), line)
            line = _HTML_ATTR.sub(lambda m: m.group(1) + _rewrite(m.group(2), repo_path, site_path, root)
                                  + m.group(3), line)
        out.append(line)
    return "\n".join(out)
