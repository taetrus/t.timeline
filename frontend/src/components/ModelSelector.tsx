import { useState, useEffect } from 'react';
import { modelApi } from '../api';
import { ModelStatus, AvailableModel } from '../types';
import './ModelSelector.css';

interface ModelSelectorProps {
  onModelChange?: (modelId: string) => void;
}

const ModelSelector = ({ onModelChange }: ModelSelectorProps) => {
  const [status, setStatus] = useState<ModelStatus | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);

  useEffect(() => {
    loadModelStatus();
  }, []);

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

  if (loading && !status) {
    return (
      <div className="model-selector">
        <span className="model-loading">Loading models...</span>
      </div>
    );
  }

  if (error && !status) {
    return (
      <div className="model-selector model-error">
        <span>{error}</span>
        <button className="model-retry-btn" onClick={loadModelStatus}>
          Retry
        </button>
      </div>
    );
  }

  if (!status) return null;

  return (
    <div className="model-selector">
      <span className={`model-provider ${status.provider}`}>
        {status.provider === 'openrouter' ? 'OpenRouter' : 'LMStudio'}
      </span>

      <select
        className="model-dropdown"
        value={status.currentModel}
        onChange={handleModelChange}
        disabled={loading}
      >
        {status.availableModels.map((model: AvailableModel) => (
          <option key={model.id} value={model.id}>
            {model.name}
            {model.isFree && status.provider === 'openrouter' ? ' (Free)' : ''}
          </option>
        ))}
        {/* Include current model if not in list */}
        {!status.availableModels.some((m) => m.id === status.currentModel) && (
          <option value={status.currentModel}>{status.currentModel}</option>
        )}
      </select>

      <button
        className="model-refresh-btn"
        onClick={handleRefresh}
        disabled={refreshing}
        title="Refresh model list"
      >
        {refreshing ? '...' : '↻'}
      </button>

      {error && <span className="model-inline-error">{error}</span>}
    </div>
  );
};

export default ModelSelector;
