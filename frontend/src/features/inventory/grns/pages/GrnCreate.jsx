import React, { useState } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { ArrowLeft, ClipboardPlus } from 'lucide-react';
import GrnForm from '../components/GrnForm';
import { grnApi } from '../services/grnApi';

export default function GrnCreate() {
  const navigate = useNavigate();
  const [searchParams] = useSearchParams();
  const initialSupplierId = searchParams.get('supplierId') || '';

  const [isSubmitting, setIsSubmitting] = useState(false);
  const [serverError, setServerError] = useState('');

  const handleCreate = async (payload, attachmentFile) => {
    setIsSubmitting(true);
    setServerError('');
    try {
      const response = await grnApi.createDraftGrn(payload);
      const created = response?.data;
      if (created?.id && attachmentFile) {
        try {
          await grnApi.uploadAttachment(created.id, attachmentFile);
        } catch (uploadErr) {
          navigate(`/inventory/grns/${created.id}`, {
            state: {
              flashWarning:
                uploadErr.response?.data?.message ||
                'Draft GRN was saved, but the invoice attachment upload failed. You can retry from the details page.',
            },
          });
          return;
        }
      }
      navigate(`/inventory/grns/${created.id}`, {
        state: {
          flashSuccess: response?.message || `GRN #${created.grnNumber} saved as draft.`,
        },
      });
    } catch (err) {
      setServerError(err.response?.data?.message || 'Unable to create draft GRN.');
    } finally {
      setIsSubmitting(false);
    }
  };

  return (
    <div className="max-w-7xl mx-auto px-4 sm:px-6 lg:px-8 py-8 space-y-6">
      <div className="flex items-center justify-between">
        <div>
          <Link
            to="/inventory/grns"
            className="inline-flex items-center gap-1.5 text-xs font-semibold text-blue-600 hover:text-blue-800 mb-2"
          >
            <ArrowLeft className="w-4 h-4" />
            Back to GRN List
          </Link>
          <h1 className="text-2xl font-bold text-gray-900 flex items-center gap-2.5">
            <ClipboardPlus className="w-7 h-7 text-blue-600" />
            Create Draft Goods Received Note
          </h1>
          <p className="text-sm text-gray-600 mt-1">
            Record supplier deliveries for the active branch. Stock posting is performed upon confirmation in Phase 5.4.
          </p>
        </div>
      </div>

      <GrnForm
        initialSupplierId={initialSupplierId}
        onSubmit={handleCreate}
        isSubmitting={isSubmitting}
        serverError={serverError}
      />
    </div>
  );
}
