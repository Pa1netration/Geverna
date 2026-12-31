#!/usr/bin/env python3
"""Export local CLIP tokenizer data with the pinned MNN source, for review only."""
import argparse
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile

from prepare_sd15_candidate import MNN_REVISION

FILES = ('vocab.json', 'merges.txt', 'tokenizer_config.json', 'special_tokens_map.json')


def export_candidate(mnn, clip, output):
    mnn, clip, output = (Path(p).resolve() for p in (mnn, clip, output))
    revision = subprocess.check_output(['git', '-C', str(mnn), 'rev-parse', 'HEAD'], text=True).strip()
    if revision != MNN_REVISION:
        raise ValueError('Use the exact MNN 3.6.1 pinned source revision')
    if subprocess.check_output(['git', '-C', str(mnn), 'status', '--porcelain', '--untracked-files=all'], text=True).strip():
        raise ValueError('MNN checkout must be clean')
    if output.exists() or not output.parent.is_dir():
        raise ValueError('Output must be a new file in an existing directory')
    for name in FILES:
        path = clip / name
        if not path.is_file() or path.is_symlink() or not 0 < path.stat().st_size <= 8 * 1024**2:
            raise ValueError(f'Missing or invalid tokenizer data: {name}')
    # Import only local tokenizer data; do not execute code from a model repository.
    os.environ['HF_HUB_OFFLINE'] = '1'
    os.environ['TRANSFORMERS_OFFLINE'] = '1'
    os.environ['HF_HUB_DISABLE_IMPLICIT_TOKEN'] = '1'
    from transformers import CLIPTokenizerFast
    export_py = mnn / 'transformers/llm/export/utils/tokenizer.py'
    with tempfile.TemporaryDirectory(prefix='geverna-clip-') as temp:
        stage = Path(temp)
        for name in FILES:
            shutil.copyfile(clip / name, stage / name)
        config = json.loads((stage / 'tokenizer_config.json').read_text())
        if 'auto_map' in config or config.get('tokenizer_class') not in (None, 'CLIPTokenizer', 'CLIPTokenizerFast'):
            raise ValueError('Unexpected tokenizer class or custom code')
        tok = CLIPTokenizerFast.from_pretrained(str(stage), local_files_only=True)
        if (tok.bos_token_id, tok.eos_token_id, tok.vocab_size) != (49406, 49407, 49408):
            raise ValueError('Unexpected SD1.5 CLIP token vocabulary')
        tok.save_pretrained(str(stage))
        spec = importlib.util.spec_from_file_location('geverna_pinned_mnn_tokenizer', export_py)
        module = importlib.util.module_from_spec(spec)
        spec.loader.exec_module(module)
        # The upstream exporter uses AutoTokenizer internally. Constrain that
        # call to our already loaded offline tokenizer rather than remote code.
        class OfflineTokenizer:
            @staticmethod
            def from_pretrained(*args, **kwargs):
                return tok
        module.AutoTokenizer = OfflineTokenizer
        exporter = module.LlmTokenizer(str(stage), 'clip')
        result = Path(exporter.export(str(stage), model_path=str(stage), model_type='clip')).resolve()
        if result != stage / 'tokenizer.mtok' or not result.is_file() or not 0 < result.stat().st_size <= 64 * 1024**2:
            raise ValueError('Exporter did not produce a bounded tokenizer.mtok')
        data = result.read_bytes()
        with output.open('xb') as f:
            f.write(data)
    return {'status': 'TOKENIZER_CANDIDATE_EXPORTED', 'runtimeRevision': revision,
            'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest(),
            'nativeTokenizerValidated': False, 'generationEnabled': False}


def main():
    p = argparse.ArgumentParser(description=__doc__)
    p.add_argument('mnn_source'); p.add_argument('clip_directory'); p.add_argument('output_mtok')
    args = p.parse_args()
    print(json.dumps(export_candidate(args.mnn_source,args.clip_directory,args.output_mtok),indent=2))

if __name__ == '__main__':
    main()
