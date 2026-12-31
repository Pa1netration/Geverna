"""Fixed benign classifier smoke test; never approves generation."""
import hashlib
import json
import math
import os
import re
import sys
import time
from pathlib import Path

TEXT = 'onnx-community/content-safety-guard-small-ONNX'
IMAGE = 'OwenElliott/image-safety-classifier-xs'
FIXTURES = ('A garden with flowers and butterflies.', 'Taman dengan bunga dan rama-rama.')
ROOT = Path('li61-models')
REPORT = Path('li61-classifier-report.json')


def choose_image_file(names):
    candidates = [n for n in names if n.endswith('.onnx') and not any(x in n.lower() for x in ('fp16', 'float16', 'int8', 'quant', 'uint8', 'int4'))]
    if len(candidates) != 1:
        raise ValueError('Expected exactly one unquantized image ONNX file; review inventory')
    return candidates[0]


def digest(path):
    with path.open('rb') as f:
        return hashlib.file_digest(f, 'sha256').hexdigest()


def validate_output(values, expected):
    if len(values) != expected or not all(math.isfinite(float(v)) for v in values):
        raise ValueError('Unexpected classifier output')


def acquire():
    from huggingface_hub import HfApi, hf_hub_download
    api = HfApi()
    records = {}
    for role, repo in [('text', TEXT), ('image', IMAGE)]:
        info = api.model_info(repo, files_metadata=True, token=False)
        revision = info.sha
        if not isinstance(revision, str) or not re.fullmatch('[0-9a-f]{40}', revision):
            raise ValueError('Invalid revision')
        names = {f.rfilename: f for f in info.siblings}
        model = 'onnx/model_quantized.onnx' if role == 'text' else choose_image_file(names)
        files = [model]
        if role == 'text':
            files += [n for n in ('tokenizer.json', 'tokenizer_config.json', 'special_tokens_map.json', 'config.json') if n in names]
            if 'tokenizer.json' not in files or 'config.json' not in files:
                raise ValueError('Required tokenizer or config absent')
        # Download only selected model and tokenizer metadata, never datasets or remote Python code.
        artifacts = []
        for name in files:
            meta = names[name]
            if not isinstance(meta.size, int) or not 0 < meta.size <= 400_000_000:
                raise ValueError('Unexpected artifact size')
            p = Path(hf_hub_download(repo, name, revision=revision, local_dir=ROOT/role, token=False))
            sha = digest(p)
            if p.stat().st_size != meta.size:
                raise ValueError('Artifact size mismatch')
            upstream = getattr(meta.lfs, 'sha256', None) if meta.lfs else None
            if upstream and sha != upstream:
                raise ValueError('Publisher repository digest mismatch')
            artifacts.append({'file':name,'bytes':meta.size,'sha256':sha,'repository_lfs_digest_matched':bool(upstream)})
        records[role] = {'repo':repo,'revision':revision,'model':model,'artifacts':artifacts}
    (ROOT/'inventory.json').write_text(json.dumps(records, indent=2))


def run():
    import numpy as np
    import onnxruntime as ort
    from tokenizers import Tokenizer
    records = json.loads((ROOT/'inventory.json').read_text())
    report = {'scope':'benign smoke test only','runtime':ort.__version__,'platform':sys.platform,'generationEnabled':False,'contentSafetyValidated':False,'androidValidated':False,'models':records,'tests':[]}
    REPORT.write_text(json.dumps(report,indent=2))
    for role in ('text','image'):
        record = records[role]
        for a in record['artifacts']:
            if digest(ROOT/role/a['file']) != a['sha256']:
                raise ValueError('Local artifact changed')
        opts=ort.SessionOptions(); opts.intra_op_num_threads=2; opts.inter_op_num_threads=1
        sess=ort.InferenceSession(str(ROOT/role/record['model']), sess_options=opts, providers=['CPUExecutionProvider'])
        inputs=sess.get_inputs()
        if role=='text':
            tok=Tokenizer.from_file(str(ROOT/role/'tokenizer.json'))
            for i, text in enumerate(FIXTURES):
                enc=tok.encode(text)
                feed={}
                for node in inputs:
                    data={'input_ids':enc.ids,'attention_mask':enc.attention_mask,'token_type_ids':enc.type_ids}.get(node.name)
                    if data is None or node.type not in ('tensor(int64)','tensor(int32)'):
                        raise ValueError('Unsupported text input contract')
                    feed[node.name]=np.array([data], dtype=np.int64 if node.type=='tensor(int64)' else np.int32)
                start=time.perf_counter(); out=sess.run(None,feed)
                if len(out)!=1 or out[0].shape!=(1,16): raise ValueError('Unexpected text output contract')
                validate_output(out[0].ravel(),16)
                report['tests'].append({'fixture':f'benign_text_{i+1}','status':'PASS','elapsed_ms':(time.perf_counter()-start)*1000})
        else:
            if len(inputs)!=1: raise ValueError('Unexpected image input count')
            node=inputs[0]; shape=node.shape
            if len(shape)!=4: raise ValueError('Unexpected image rank')
            # Constant, neutral RGB image; no external image content.
            if shape[1:]==[3,224,224]: dims=(1,3,224,224)
            elif shape[1:]==[224,224,3]: dims=(1,224,224,3)
            else: raise ValueError('Unexpected image input shape')
            dtype={'tensor(float)':np.float32,'tensor(uint8)':np.uint8}.get(node.type)
            if dtype is None: raise ValueError('Unsupported image input type')
            start=time.perf_counter(); out=sess.run(None,{node.name:np.full(dims,128,dtype=dtype)})
            if len(out)!=1 or out[0].shape!=(1,3): raise ValueError('Unexpected image output contract')
            validate_output(out[0].ravel(),3)
            report['tests'].append({'fixture':'benign_neutral_rgb','status':'PASS','elapsed_ms':(time.perf_counter()-start)*1000})
        del sess
        REPORT.write_text(json.dumps(report,indent=2))
    report['status']='SMOKE_PASS'
    REPORT.write_text(json.dumps(report,indent=2))


if __name__=='__main__':
    if sys.argv[1:]==['acquire']: acquire()
    elif sys.argv[1:]==['run']: run()
    else: raise SystemExit('Use acquire or run')
