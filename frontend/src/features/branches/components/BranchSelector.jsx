import React, { useState, useEffect } from 'react';
import { useAuth } from '../../../context/AuthContext';
import { branchService } from '../services/branchService';
import { Building2, Check, ChevronDown, RefreshCw } from 'lucide-react';

export default function BranchSelector() {
  const { user, activeBranch, setActiveBranch } = useAuth();
  const [accessibleBranches, setAccessibleBranches] = useState([]);
  const [isOpen, setIsOpen] = useState(false);
  const [isSwitching, setIsSwitching] = useState(false);

  useEffect(() => {
    let isMounted = true;
    async function loadBranches() {
      try {
        const branches = await branchService.getAccessibleBranches();
        if (isMounted) {
          setAccessibleBranches(branches);
        }
      } catch (err) {
        console.error('Failed to load accessible branches:', err);
      }
    }

    if (user) {
      loadBranches();
    }
    return () => {
      isMounted = false;
    };
  }, [user]);

  const handleBranchSelect = async (branch) => {
    if (activeBranch?.id === branch.id || isSwitching) {
      setIsOpen(false);
      return;
    }

    setIsSwitching(true);
    try {
      const updated = await branchService.switchBranch(branch.id);
      setActiveBranch(updated);
      setIsOpen(false);
    } catch (err) {
      console.error('Branch switch failed:', err);
    } finally {
      setIsSwitching(false);
    }
  };

  if (!activeBranch && accessibleBranches.length === 0) {
    return (
      <div className="flex items-center gap-1.5 px-3 py-1 bg-amber-500/20 text-amber-200 text-xs rounded-lg border border-amber-500/30">
        <Building2 className="w-3.5 h-3.5" />
        <span>No Assigned Branch</span>
      </div>
    );
  }

  // If user only has access to one branch, show as a static badge
  if (accessibleBranches.length <= 1) {
    return (
      <div className="flex items-center gap-1.5 px-3 py-1 bg-white/10 text-blue-100 text-xs rounded-lg border border-white/20">
        <Building2 className="w-3.5 h-3.5 text-blue-300" />
        <span className="font-medium">{activeBranch?.branchName || 'Main Branch'}</span>
        <span className="text-[10px] text-blue-300 font-mono">[{activeBranch?.branchCode}]</span>
      </div>
    );
  }

  return (
    <div className="relative">
      <button
        type="button"
        onClick={() => setIsOpen(!isOpen)}
        disabled={isSwitching}
        className="flex items-center gap-2 px-3 py-1.5 bg-white/10 hover:bg-white/15 text-white text-xs font-medium rounded-lg border border-white/20 transition-colors focus:outline-none focus:ring-2 focus:ring-blue-400"
      >
        <Building2 className="w-3.5 h-3.5 text-blue-300" />
        <span>{activeBranch?.branchName || 'Select Branch'}</span>
        {isSwitching ? (
          <RefreshCw className="w-3 h-3 animate-spin text-blue-300 ml-1" />
        ) : (
          <ChevronDown className="w-3.5 h-3.5 text-blue-300" />
        )}
      </button>

      {isOpen && (
        <>
          <div className="fixed inset-0 z-40" onClick={() => setIsOpen(false)} />
          <div className="absolute right-0 mt-2 w-64 bg-white rounded-xl shadow-xl border border-gray-200 py-1 z-50 overflow-hidden">
            <div className="px-3 py-2 border-b border-gray-100 bg-gray-50 text-[11px] font-semibold text-gray-500 uppercase tracking-wider">
              Accessible Branches ({accessibleBranches.length})
            </div>
            <div className="max-h-60 overflow-y-auto py-1">
              {accessibleBranches.map((branch) => {
                const isSelected = activeBranch?.id === branch.id;
                return (
                  <button
                    key={branch.id}
                    onClick={() => handleBranchSelect(branch)}
                    className={`w-full flex items-center justify-between px-3 py-2 text-left text-xs transition-colors ${
                      isSelected ? 'bg-blue-50 text-[#2563EB] font-semibold' : 'text-gray-700 hover:bg-gray-50'
                    }`}
                  >
                    <div>
                      <div className="flex items-center gap-1.5">
                        <span>{branch.branchName}</span>
                        {branch.isMainBranch && (
                          <span className="text-[10px] bg-blue-100 text-blue-800 px-1.5 py-0.2 rounded font-normal">
                            Main
                          </span>
                        )}
                      </div>
                      <div className="text-[10px] text-gray-400 font-mono">{branch.branchCode}</div>
                    </div>
                    {isSelected && <Check className="w-4 h-4 text-[#2563EB]" />}
                  </button>
                );
              })}
            </div>
          </div>
        </>
      )}
    </div>
  );
}
