"""Prints the lines of ci/tests.txt that machine N runs. Lines without @n go to machine 1."""
import sys
for l in open('ci/tests.txt'):
    l=l.strip()
    if not l or l[0]=='#': continue
    n='1'
    if l[0]=='@': n,l=l[1:].split(None,1)
    if n==sys.argv[1]: print(l)
