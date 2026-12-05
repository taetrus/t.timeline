import { useState, useEffect, useMemo } from 'react';
import { RefreshCw } from 'lucide-react';
import { modelApi } from '../api';
import { ModelStatus, AvailableModel } from '../types';
import './ModelSelector.css';

interface ModelSelectorProps {
  onModelChange?: (modelId: string) => void;
  /** Reports the loaded or changed model status, e.g. for the top bar. */
  onStatusChange?: (status: ModelStatus) => void;
}

interface ModelFilters {
  freeOnly: boolean;
  toolCapableOnly: boolean;
}

const FILTER_STORAGE_KEY = 'timeline-model-filters';

const DEFAULT_FILTERS: ModelFilters = {
  freeOnly: false,
  toolCapableOnly: true,
};

const loadFilters = (): ModelFilters => {
  try {
    const stored = localStorage.getItem(FILTER_STORAGE_KEY);
    if (stored) {
      return { ...DEFAULT_FILTERS, ...JSON.parse(stored) };
    }
  } catch (e) {
    console.error('Failed to load model filters:', e);
  }
  return DEFAULT_FILTERS;
};

const saveFilters = (filters: ModelFilters) => {
  try {
    localStorage.setItem(FILTER_STORAGE_KEY, JSON.stringify(filters));
  } catch (e) {
    console.error('Failed to save model filters:', e);
  }
};

const ModelSelector = ({ onModelChange, onStatusChange }: ModelSelectorProps) => {
  const [status, setStatus] = useState<ModelStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [filters, setFilters] = useState<ModelFilters>(loadFilters);

  useEffect(() => {
    loadModelStatus();
  }, []);

  useEffect(() => {
    if (status) onStatusChange?.(status);
  }, [status, onStatusChange]);

  const loadModelStatus = async () => {
    try {
      setLoading(true);
      setError(null);
      const modelStatus = await modelApi.getStatus();
      setStatus(modelStatus);
    } catch (err) {
      console.error('Failed to load model status:', err);
      setError('Failed to load models');
    } finally {
      setLoading(false);
    }
  };

  const handleModelChange = async (event: React.ChangeEvent<HTMLSelectElement>) => {
    const modelId = event.target.value;
    if (!modelId || modelId === status?.currentModel) return;

    try {
      setLoading(true);
      const newStatus = await modelApi.selectModel(modelId);
      setStatus(newStatus);
      onModelChange?.(modelId);
    } catch (err) {
      console.error('Failed to change model:', err);
      setError('Failed to change model');
    } finally {
      setLoading(false);
    }
  };

  const handleRefresh = async () => {
    try {
      setRefreshing(true);
      setError(null);
      const newStatus = await modelApi.refreshModels();
      setStatus(newStatus);
    } catch (err) {
      console.error('Failed to refresh models:', err);
      setError('Failed to refresh');
    } finally {
      setRefreshing(false);
    }
  };

  const handleFilterChange = (key: keyof ModelFilters, value: boolean) => {
    const newFilters = { ...filters, [key]: value };
    setFilters(newFilters);
    saveFilters(newFilters);
  };

  // Filter models based on current filter settings
  const filteredModels = useMemo(() => {
    if (!status?.availableModels) return [];

    return status.availableModels.filter((model: AvailableModel) => {
      // For non-OpenRouter, don't apply filters
      if (status.provider !== 'openrouter') return true;

      if (filters.freeOnly && !model.isFree) return false;
      if (filters.toolCapableOnly && !model.supportsTools) return false;
      return true;
    });
  }, [status?.availableModels, status?.provider, filters]);

  if (loading && !status) {
    return (
      <div className="model-selector">
        <span className="model-loading">Loading models…</span>
      </div>
    );
  }

  if (error && !status) {
    return (
      <div className="model-selector model-error">
        <span>{error}</span>
        <button type="button" className="btn" onClick={loadModelStatus}>
          Retry
        </button>
      </div>
    );
  }

  if (!status) return null;

  const isOpenRouter = status.provider === 'openrouter';

  return (
    <div className="model-selector">
      <div className="model-selector-row">
        <span className={`model-provider ${status.provider}`}>
          {isOpenRouter ? 'OpenRouter' : 'LMStudio'}
        </span>

        <label htmlFor="model-dropdown" className="visually-hidden">AI model</label>
        <select
          id="model-dropdown"
          className="model-dropdown"
          value={status.currentModel}
          onChange={handleModelChange}
          disabled={loading}
        >
          {filteredModels.map((model: AvailableModel) => (
            <option key={model.id} value={model.id}>
              {model.name}
              {model.isFree && isOpenRouter ? ' (free)' : ''}
            </option>
          ))}
          {/* Include current model if not in filtered list */}
          {!filteredModels.some((m: AvailableModel) => m.id === status.currentModel) && (
            <option value={status.currentModel}>{status.currentModel}</option>
          )}
        </select>

        <button
          type="button"
          className="btn btn-icon btn-quiet"
          onClick={handleRefresh}
          disabled={refreshing}
          title="Refresh model list"
          aria-label="Refresh model list"
        >
          <RefreshCw className={refreshing ? 'model-spin' : undefined} aria-hidden="true" />
        </button>
      </div>

      {isOpenRouter && (
        <div className="model-filters">
          <label className="model-filter-option">
            <input
              type="checkbox"
              checked={filters.freeOnly}
              onChange={(e) => handleFilterChange('freeOnly', e.target.checked)}
            />
            <span>Free</span>
          </label>
          <label className="model-filter-option">
            <input
              type="checkbox"
              checked={filters.toolCapableOnly}
              onChange={(e) => handleFilterChange('toolCapableOnly', e.target.checked)}
            />
            <span>Tool calling</span>
          </label>
          <span className="model-count data">{filteredModels.length} models</span>
        </div>
      )}

      {error && <span className="model-inline-error">{error}</span>}
    </div>
  );
};

export default ModelSelector;
