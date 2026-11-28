from __future__ import annotations

import json
from pathlib import Path
from typing import Any

import numpy as np
import pandas as pd
from sklearn.feature_extraction.text import CountVectorizer, TfidfVectorizer
from sklearn.metrics.pairwise import cosine_similarity, linear_kernel

class MovieNotFound(KeyError):
    pass

def parse_list(cell: Any) -> list:
    if not isinstance(cell, str) or not cell:
        return []
    try:
        value = json.loads(cell)
    except ValueError:
        return []
    return value if isinstance(value, list) else []

def get_list(x: list) -> list:
    names = [i["name"] for i in x if isinstance(i, dict) and "name" in i]
    return names[:3]

def clean_data(x):
    if isinstance(x, list):
        return [str.lower(i.replace(" ", "")) for i in x]
    if isinstance(x, str):
        return str.lower(x.replace(" ", ""))
    return ""

def create_soup(x) -> str:
    return " ".join(x["keywords"]) + " " + " ".join(x["genres"])

def weighted_rating(vote_count, vote_avg, min_votes, mean_rating):
    return (vote_count / (vote_count + min_votes)) * vote_avg + (min_votes / (min_votes + vote_count)) * mean_rating

