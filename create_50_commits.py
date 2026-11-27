"""Create exactly 50 descriptive commits from a working tree of >= 50 changed files.
Run from the AutoCare repository root: python create_50_commits.py
No network access; the script never pushes.
"""
import fnmatch
import os
import subprocess
import sys
from collections import OrderedDict

TARGET = 50

def git(*args, check=True):
    return subprocess.run(['git', *args], stdout=subprocess.PIPE, stderr=subprocess.PIPE, check=check)

def txt(*args):
    r = git(*args, check=False)
    return r.stdout.decode('utf-8', 'replace').strip(), r.returncode

# Specific groups are checked in order; the final catch-all captures unseen files.
# All messages intentionally have no Conventional Commit prefixes.
RULES = [
 ('Add audit activity entities', 'backend/src/main/java/com/autocare/audit/entity/*'),
 ('Add audit activity repositories', 'backend/src/main/java/com/autocare/audit/repository/*'),
 ('Implement audit logging services', 'backend/src/main/java/com/autocare/audit/service/*'),
 ('Implement authentication endpoints and request models', 'backend/src/main/java/com/autocare/auth/controller/*', 'backend/src/main/java/com/autocare/auth/dto/*'),
 ('Implement authentication business services', 'backend/src/main/java/com/autocare/auth/service/*'),
 ('Implement branch management endpoints', 'backend/src/main/java/com/autocare/branch/controller/*'),
 ('Add branch request and response models', 'backend/src/main/java/com/autocare/branch/dto/*'),
 ('Add branch entities and repositories', 'backend/src/main/java/com/autocare/branch/entity/*', 'backend/src/main/java/com/autocare/branch/repository/*'),
 ('Implement branch management services', 'backend/src/main/java/com/autocare/branch/service/*'),
 ('Improve shared error handling and utilities', 'backend/src/main/java/com/autocare/common/*'),
 ('Implement company management endpoints', 'backend/src/main/java/com/autocare/company/controller/*'),
 ('Add company request and response models', 'backend/src/main/java/com/autocare/company/dto/*'),
 ('Create company and credit account entities', 'backend/src/main/java/com/autocare/company/entity/*'),
 ('Add company data mapping and persistence', 'backend/src/main/java/com/autocare/company/mapper/*', 'backend/src/main/java/com/autocare/company/repository/*'),
 ('Implement company and fleet management services', 'backend/src/main/java/com/autocare/company/service/*'),
 ('Configure application persistence and initialization', 'backend/src/main/java/com/autocare/config/*'),
 ('Implement customer management endpoints', 'backend/src/main/java/com/autocare/customer/controller/*'),
 ('Add customer validation and request models', 'backend/src/main/java/com/autocare/customer/dto/*'),
 ('Create customer entities and status converters', 'backend/src/main/java/com/autocare/customer/entity/*'),
 ('Add customer persistence and mapping', 'backend/src/main/java/com/autocare/customer/repository/*', 'backend/src/main/java/com/autocare/customer/mapper/*'),
 ('Implement customer management services', 'backend/src/main/java/com/autocare/customer/service/*'),
 ('Implement workshop service catalog endpoints', 'backend/src/main/java/com/autocare/masterdata/service/controller/*'),
 ('Add workshop service request models', 'backend/src/main/java/com/autocare/masterdata/service/dto/*'),
 ('Add workshop service data models and repositories', 'backend/src/main/java/com/autocare/masterdata/service/entity/*', 'backend/src/main/java/com/autocare/masterdata/service/repository/*', 'backend/src/main/java/com/autocare/masterdata/service/mapper/*'),
 ('Implement workshop service catalog operations', 'backend/src/main/java/com/autocare/masterdata/service/service/*'),
 ('Implement vehicle type reference data', 'backend/src/main/java/com/autocare/masterdata/vehicletype/*'),
 ('Strengthen application authentication and authorization', 'backend/src/main/java/com/autocare/security/*'),
 ('Implement administrator and user endpoints', 'backend/src/main/java/com/autocare/user/controller/*', 'backend/src/main/java/com/autocare/user/dto/*'),
 ('Add user roles status and persistence', 'backend/src/main/java/com/autocare/user/entity/*', 'backend/src/main/java/com/autocare/user/repository/*'),
 ('Implement user management operations', 'backend/src/main/java/com/autocare/user/service/*'),
 ('Implement vehicle management endpoints', 'backend/src/main/java/com/autocare/vehicle/controller/*'),
 ('Add vehicle request and response models', 'backend/src/main/java/com/autocare/vehicle/dto/*'),
 ('Add vehicle ownership entities', 'backend/src/main/java/com/autocare/vehicle/entity/*'),
 ('Implement vehicle persistence and mapping', 'backend/src/main/java/com/autocare/vehicle/repository/*', 'backend/src/main/java/com/autocare/vehicle/mapper/*'),
 ('Implement vehicle transfers and management services', 'backend/src/main/java/com/autocare/vehicle/service/*', 'backend/src/main/java/com/autocare/vehicle/util/*'),
 ('Add security and branch database migrations', 'backend/src/main/resources/db/migration/V2*', 'backend/src/main/resources/db/migration/V3*'),
 ('Add customer and vehicle database migrations', 'backend/src/main/resources/db/migration/V4*', 'backend/src/main/resources/db/migration/V5*', 'backend/src/main/resources/db/migration/V6*', 'backend/src/main/resources/db/migration/V7*'),
 ('Add authentication branch and company tests', 'backend/src/test/java/com/autocare/auth/*', 'backend/src/test/java/com/autocare/branch/*', 'backend/src/test/java/com/autocare/company/*'),
 ('Add customer and workshop service tests', 'backend/src/test/java/com/autocare/customer/*', 'backend/src/test/java/com/autocare/masterdata/*'),
 ('Add vehicle security and health tests', 'backend/src/test/java/com/autocare/vehicle/*', 'backend/src/test/java/com/autocare/security/*', 'backend/src/test/java/com/autocare/health/*'),
 ('Configure frontend tooling and automated tests', 'frontend/package*.json', 'frontend/vite.config.js', 'frontend/src/test/*'),
 ('Build login and authentication user experience', 'frontend/src/features/auth/*'),
 ('Add branch switching and branch API integrations', 'frontend/src/features/branches/*'),
 ('Build company forms fleet and credit account interfaces', 'frontend/src/features/companies/components/*'),
 ('Implement company pages and API integration', 'frontend/src/features/companies/pages/*', 'frontend/src/features/companies/services/*', 'frontend/src/features/companies/__tests__/*'),
 ('Implement customer management screens', 'frontend/src/features/customers/*'),
 ('Build workshop services management interface', 'frontend/src/features/masterdata/*'),
 ('Implement user administration interface', 'frontend/src/features/users/*'),
 ('Build vehicle management and ownership flows', 'frontend/src/features/vehicles/*'),
 ('Integrate dashboard navigation and protected pages', 'frontend/src/pages/*', 'frontend/src/routes/*', 'frontend/src/components/*', 'frontend/src/App.jsx'),
 ('Update shared project files and remaining changes', '*'),
]

def category(path):
    p = path.replace('\\', '/').lower()
    for i, (message, *patterns) in enumerate(RULES):
        if any(fnmatch.fnmatchcase(p, pat.lower()) for pat in patterns):
            return i
    raise AssertionError(path)


def run():
    root, rc = txt('rev-parse', '--show-toplevel')
    if rc:
        sys.exit('ERROR: Run inside the AutoCare Git repository.')
    if os.path.abspath(os.getcwd()).lower() != os.path.abspath(root).lower():
        sys.exit('ERROR: Run from the Git repository root, not a subfolder.')
    staged, rc = txt('diff', '--cached', '--name-only')
    if staged:
        sys.exit('ERROR: Files are already staged. Commit or unstage them before running, to avoid mixing commits.')
    if not os.path.isfile('.gitignore'):
        sys.exit('ERROR: Create/check .gitignore before proceeding.')
    # -m modified, -d deleted, -o other/untracked; ignore rules applied to untracked files.
    result = git('ls-files', '-m', '-d', '-o', '--exclude-standard', '-z')
    files = sorted(set(os.fsdecode(p) for p in result.stdout.split(b'\0') if p))
    if len(files) < TARGET:
        sys.exit(f'ERROR: Found {len(files)} changed files. Need at least {TARGET} to create {TARGET} nonempty commits.')
    groups = OrderedDict()
    for f in files:
        key = category(f)
        groups.setdefault(key, []).append(f)
    batches = [(RULES[k][0], v) for k, v in groups.items()]
    # If >50 topics, fold the smallest topic into its closest neighbor.
    while len(batches) > TARGET:
        idx = min(range(len(batches)), key=lambda i: (len(batches[i][1]), i))
        dest = idx - 1 if idx == len(batches) - 1 else idx + 1
        n, fs = batches[idx]
        batches[dest][1].extend(fs)
        batches.pop(idx)
    # If <50 topics, split the largest groups, keeping each commit nonempty.
    while len(batches) < TARGET:
        idx = max(range(len(batches)), key=lambda i: len(batches[i][1]))
        label, fs = batches.pop(idx)
        if len(fs) < 2:
            sys.exit('ERROR: Cannot create 50 nonempty groups.')
        mid = len(fs) // 2
        batches[idx:idx] = [(label + ' - first set', fs[:mid]), (label + ' - second set', fs[mid:])]
    assert len(batches) == TARGET
    print(f'\nPrepared {len(files)} files in exactly {len(batches)} commits:\n')
    for i, (label, fs) in enumerate(batches, 1):
        print(f'{i:02d}. {label} ({len(fs)} files)')
    print('\nReview the plan above before continuing.')
    if input('Type YES to make these 50 commits: ').strip() != 'YES':
        sys.exit('Cancelled. No commits created.')
    for i, (label, fs) in enumerate(batches, 1):
        r = subprocess.run(['git', 'add', '-A', '--', *fs])
        if r.returncode:
            sys.exit(f'ERROR: Staging failed for group {i}; no further commits made.')
        r = subprocess.run(['git', 'commit', '-m', label])
        if r.returncode:
            sys.exit(f'ERROR: Commit {i} failed; inspect git status before retrying.')
    print('\nCreated 50 commits. Verify: git status && git log --oneline -50')
    print('Nothing has been pushed to GitHub.')

if __name__ == '__main__':
    run()
