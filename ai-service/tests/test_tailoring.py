import pytest
from fastapi import HTTPException
from app.main import parse_suggestions


def test_parse_suggestions_accepts_supported_resume_fields():
    raw = """{
      "suggestions": [
        {
          "targetPath": "summary",
          "section": "summary",
          "originalText": "Java developer",
          "suggestedText": "Java backend developer with API experience",
          "rationale": "Aligns the summary with the role",
          "evidence": "The job description asks for Java backend development"
        },
        {
          "targetPath": "experience.0.description",
          "section": "experience",
          "originalText": "Built APIs",
          "suggestedText": "Built REST APIs",
          "rationale": "Clarifies the existing work",
          "evidence": "REST API development is required"
        }
      ]
    }"""
    result = parse_suggestions(raw)
    assert len(result) == 2
    assert result[0]["targetPath"] == "summary"
    assert result[1]["targetPath"] == "experience.0.description"


def test_parse_suggestions_rejects_unsupported_targets():
    result = parse_suggestions(
        '{"suggestions":[{"targetPath":"skills.0","suggestedText":"Kubernetes"}]}'
    )
    assert result == []


def test_parse_suggestions_deduplicates_target_paths():
    result = parse_suggestions(
        '{"suggestions":['
        '{"targetPath":"summary","suggestedText":"First version"},'
        '{"targetPath":"summary","suggestedText":"Second version"}]}'
    )
    assert len(result) == 1
    assert result[0]["suggestedText"] == "First version"


def test_parse_suggestions_rejects_invalid_json():
    with pytest.raises(HTTPException) as error:
        parse_suggestions("not json")
    assert error.value.status_code == 502


def test_parse_suggestions_validates_target_indexes_and_exact_source_text():
    resume = (
        '{"summary":"  Java developer  ",'
        '"experience":[{"description":"Built APIs"}],'
        '"projects":[]}'
    )
    raw = """{
      "suggestions": [
        {"targetPath":"summary","originalText":"  Java developer  ","suggestedText":"Java backend developer"},
        {"targetPath":"experience.4.description","originalText":"Missing","suggestedText":"Invalid index"},
        {"targetPath":"experience.0.description","originalText":"Built API","suggestedText":"Stale source"}
      ]
    }"""
    result = parse_suggestions(raw, resume)
    assert len(result) == 1
    assert result[0]["targetPath"] == "summary"
    assert result[0]["originalText"] == "  Java developer  "


def test_parse_suggestions_accepts_matching_experience_source():
    resume = '{"experience":[{"description":"Built REST APIs"}]}'
    raw = (
        '{"suggestions":[{"targetPath":"experience.0.description",'
        '"originalText":"Built REST APIs","suggestedText":"Built REST APIs for banking services"}]}'
    )
    result = parse_suggestions(raw, resume)
    assert len(result) == 1


def test_internal_ai_endpoint_rejects_missing_key_when_configured(monkeypatch):
    import app.main as main

    monkeypatch.setattr(main, "AI_SERVICE_API_KEY", "staging-secret")
    with pytest.raises(HTTPException) as error:
        main.verify_internal_api_key(None)
    assert error.value.status_code == 401


def test_internal_ai_endpoint_accepts_matching_key(monkeypatch):
    import app.main as main

    monkeypatch.setattr(main, "AI_SERVICE_API_KEY", "staging-secret")
    main.verify_internal_api_key("staging-secret")
