import collections, json, math, sys
path=sys.argv[1]
raw=open(path,'rb').read()
text=raw.decode('utf-8-sig')
lines=text.splitlines()
has_chardef=any(l.strip().lower()=='%chardef begin' for l in lines)
escaped=any(l.strip().startswith('@format@') and 'lime-text-v2' in l for l in lines)
table={}; seen=set(); meta=[]; skipped=0
indef=not has_chardef; inkey=False
for raw_line in lines:
    t=raw_line.strip()
    if not t or t.startswith('#'): continue
    low=t.lower()
    if low=='%chardef begin': indef=True; continue
    if low=='%chardef end': indef=False; continue
    if low=='%keyname begin': inkey=True; continue
    if low=='%keyname end': inkey=False; continue
    if not indef or inkey:
        if t.startswith('@') or t.startswith('%'): meta.append(t[:60])
        continue
    if t.startswith('@') or t.startswith('%'):
        meta.append(t[:60]); continue
    if '|' in t: parts=t.split('|')
    elif '\t' in t: parts=t.split('\t')
    elif ',' in t: parts=t.split(',')
    else: parts=t.split()
    if len(parts)<2: skipped+=1; continue
    code=parts[0].strip().lower(); word=parts[1].strip()
    if not code or not word: skipped+=1; continue
    if (code,word) in seen: continue
    seen.add((code,word)); table.setdefault(code,[]).append(word)
entries=sum(len(v) for v in table.values())
lengths=collections.Counter(len(c) for c in table)
chars=collections.Counter(ch for c in table for ch in c)
wordlens=collections.Counter(len(w) for v in table.values() for w in v)
def next_chars(prefix):
    counts=collections.Counter()
    for code,words in table.items():
        if len(code)>len(prefix) and code.startswith(prefix):
            counts[code[len(prefix)]]+=len(words)
    return dict(counts.most_common())
print(json.dumps({
 "bytes":len(raw),"lines":len(lines),"has_chardef":has_chardef,"escaped_v2":escaped,
 "entries":entries,"distinct_codes":len(table),"skipped":skipped,
 "code_lengths":dict(sorted(lengths.items())),
 "code_chars":''.join(sorted(chars)),
 "word_lengths":dict(sorted(wordlens.items())),
 "metadata_sample":meta[:8],
 "next_after_empty_top":dict(list(next_chars('').items())[:10]),
},ensure_ascii=False,indent=1))

for ch in [',', '.', "'", '[', ']']:
    pos = collections.Counter(i for c in table for i, x in enumerate(c) if x == ch)
    print(repr(ch), 'codes containing:', sum(1 for c in table if ch in c),
          'positions:', dict(sorted(pos.items())))
