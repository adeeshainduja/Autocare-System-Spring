import React, { useEffect, useRef, useState } from 'react';
import { Image as ImageIcon, Upload, X } from 'lucide-react';

const MAX_IMAGE_BYTES = 2 * 1024 * 1024;
const ALLOWED_MIME_TYPES = new Set(['image/jpeg', 'image/png', 'image/webp']);
const ALLOWED_EXTENSIONS = /\.(jpg|jpeg|png|webp)$/i;

/**
 * Reusable Vehicle Type image selector with client-side validation,
 * safe URL.createObjectURL lifecycle cleanup, and current-image preservation.
 */
export default function VehicleTypeImageUpload({
  selectedFile,
  onFileSelect,
  existingImageUrl = null,
  disabled = false,
  error = '',
  onValidationError,
}) {
  const inputRef = useRef(null);
  const [previewUrl, setPreviewUrl] = useState('');
  const [existingBroken, setExistingBroken] = useState(false);

  useEffect(() => {
    setExistingBroken(false);
  }, [existingImageUrl]);

  useEffect(() => {
    if (!selectedFile) {
      setPreviewUrl('');
      return undefined;
    }
    const objectUrl = URL.createObjectURL(selectedFile);
    setPreviewUrl(objectUrl);
    return () => {
      URL.revokeObjectURL(objectUrl);
    };
  }, [selectedFile]);

  const handleFileChange = (e) => {
    const file = e.target.files?.[0];
    if (!file) return;

    const validMime = ALLOWED_MIME_TYPES.has(file.type);
    const validExt = ALLOWED_EXTENSIONS.test(file.name || '');

    if (!validMime && !validExt) {
      onValidationError?.('Vehicle image must be a JPG, JPEG, PNG, or WebP file.');
      if (inputRef.current) inputRef.current.value = '';
      return;
    }

    if (file.size === 0) {
      onValidationError?.('Selected image file is empty.');
      if (inputRef.current) inputRef.current.value = '';
      return;
    }

    if (file.size > MAX_IMAGE_BYTES) {
      onValidationError?.('Vehicle image size cannot exceed 2 MB.');
      if (inputRef.current) inputRef.current.value = '';
      return;
    }

    onValidationError?.('');
    onFileSelect?.(file);
  };

  const handleClearSelection = () => {
    onFileSelect?.(null);
    onValidationError?.('');
    if (inputRef.current) {
      inputRef.current.value = '';
    }
  };

  const activePreview = previewUrl || (!existingBroken ? existingImageUrl : '');

  return (
    <div className="space-y-2">
      <label htmlFor="vt-image-input" className="block text-xs font-bold text-gray-700">
        Vehicle Type Image <span className="font-normal text-gray-500">(Optional)</span>
      </label>

      <div className="flex items-start gap-4 p-3 rounded-xl border border-gray-200 bg-[#F6F7F9]">
        <div className="w-20 h-20 rounded-lg border border-gray-300 bg-white flex items-center justify-center overflow-hidden flex-shrink-0">
          {activePreview ? (
            <img
              src={activePreview}
              alt={selectedFile ? 'Selected vehicle type preview' : 'Current vehicle type'}
              onError={() => {
                if (!previewUrl) setExistingBroken(true);
              }}
              className="w-full h-full object-cover"
            />
          ) : (
            <ImageIcon className="w-7 h-7 text-gray-400" />
          )}
        </div>

        <div className="flex-1 space-y-2 text-xs">
          <div className="flex flex-wrap items-center gap-2">
            <label
              htmlFor="vt-image-input"
              className={`inline-flex items-center gap-1.5 px-3 py-1.5 rounded-lg border border-gray-300 bg-white text-gray-700 font-semibold cursor-pointer hover:bg-gray-50 ${
                disabled ? 'opacity-50 pointer-events-none' : ''
              }`}
            >
              <Upload className="w-3.5 h-3.5" />
              {selectedFile || existingImageUrl ? 'Change Image' : 'Select Image'}
            </label>

            <input
              ref={inputRef}
              id="vt-image-input"
              type="file"
              disabled={disabled}
              accept=".jpg,.jpeg,.png,.webp,image/jpeg,image/png,image/webp"
              onChange={handleFileChange}
              className="sr-only"
            />

            {selectedFile && (
              <button
                type="button"
                disabled={disabled}
                onClick={handleClearSelection}
                className="inline-flex items-center gap-1 px-2.5 py-1.5 rounded-lg border border-gray-300 bg-white text-gray-600 hover:bg-gray-100 font-medium"
              >
                <X className="w-3.5 h-3.5" />
                Clear Selection
              </button>
            )}
          </div>

          {selectedFile ? (
            <p className="text-[11px] text-blue-800 font-medium">
              Pending upload: <span className="font-mono">{selectedFile.name}</span>
            </p>
          ) : existingImageUrl ? (
            <p className="text-[11px] text-gray-600">
              Current saved image will be preserved unless you select a replacement.
            </p>
          ) : null}

          <p className="text-[11px] text-gray-500">
            Accepted formats: JPG, JPEG, PNG, WebP. Maximum size: 2 MB.
          </p>
        </div>
      </div>

      {error && <p className="text-xs text-rose-600 font-medium">{error}</p>}
    </div>
  );
}
