"""
Unified Application Exceptions & Provider Error Taxonomy.
Categorizes transient vs permanent failures for deterministic state machine routing.
"""
from typing import Optional


class AppException(Exception):
    """Base exception for all application errors."""
    def __init__(self, message: str, is_retryable: bool = False, details: Optional[dict] = None):
        super().__init__(message)
        self.message = message
        self.is_retryable = is_retryable
        self.details = details or {}


class ProviderError(AppException):
    """Base exception for external provider errors."""
    def __init__(self, message: str, provider_name: str = "unknown", is_retryable: bool = True, details: Optional[dict] = None):
        super().__init__(message, is_retryable=is_retryable, details=details)
        self.provider_name = provider_name


class ProviderRateLimitError(ProviderError):
    """HTTP 429 / Token or RPM rate limit exceeded (Retryable with backoff)."""
    def __init__(self, message: str, provider_name: str = "unknown", retry_after_seconds: Optional[float] = None):
        super().__init__(message, provider_name=provider_name, is_retryable=True, details={"retry_after": retry_after_seconds})
        self.retry_after_seconds = retry_after_seconds


class ProviderTimeoutError(ProviderError):
    """Network connection or execution timeout (Retryable)."""
    def __init__(self, message: str, provider_name: str = "unknown"):
        super().__init__(message, provider_name=provider_name, is_retryable=True)


class ProviderConnectionError(ProviderError):
    """Socket disconnect or service unreachable (Retryable)."""
    def __init__(self, message: str, provider_name: str = "unknown"):
        super().__init__(message, provider_name=provider_name, is_retryable=True)


class ProviderAuthError(ProviderError):
    """Invalid API key, expired token, or unauthorized access (Non-retryable / Permanent)."""
    def __init__(self, message: str, provider_name: str = "unknown"):
        super().__init__(message, provider_name=provider_name, is_retryable=False)


class ProviderInvalidInputError(ProviderError):
    """Malformed request payload or unsupported parameters (Non-retryable / Permanent)."""
    def __init__(self, message: str, provider_name: str = "unknown"):
        super().__init__(message, provider_name=provider_name, is_retryable=False)

